package com.livro.reservas.exception;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.NestedRuntimeException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Restrições que a aplicação sabe traduzir, pelo nome. */
    private static final Map<String, ExcecaoDominio> RESTRICOES = Map.of(
            "ux_usuarios_email_lower", new ConflitoException(
                    Problema.EMAIL_JA_CADASTRADO,
                    "Já existe uma conta com este e-mail."),
            "uq_salas_nome", new ConflitoException(
                    Problema.NOME_DE_SALA_JA_CADASTRADO,
                    "Já existe uma sala com este nome."),
            "ex_reservas_sem_sobreposicao", new ConflitoException(
                    Problema.CONFLITO_DE_HORARIO,
                    "A sala já possui reserva confirmada que se sobrepõe"
                    + " ao intervalo pedido."));

    private final Counter conflitosDeHorario;
    private final Counter recursosOcupados;

    GlobalExceptionHandler(MeterRegistry metricas) {
        this.conflitosDeHorario = conflitos(metricas, "conflito-de-horario");
        this.recursosOcupados = conflitos(metricas, "recurso-ocupado");
    }

    /** Registrado na partida: a série existe, com zero, antes do 1º 409. */
    private static Counter conflitos(MeterRegistry metricas, String tipo) {
        return Counter.builder("reservas.conflitos")
                .description("Reservas recusadas com 409, por tipo")
                .tag("tipo", tipo)
                .register(metricas);
    }

    @ExceptionHandler(ExcecaoDominio.class)
    ResponseEntity<ProblemDetail> dominio(ExcecaoDominio e) {
        Problema p = e.getProblema();
        if (p == Problema.CONFLITO_DE_HORARIO) {
            conflitosDeHorario.increment();
        }
        String slug = p.name().toLowerCase().replace('_', '-');
        HttpStatus status = status(p);
        return ResponseEntity.status(status)
                .body(Problemas.criar(status, slug, titulo(p),
                        e.getMessage(), p.regra()));
    }

    @ExceptionHandler(AuthenticationServiceException.class)
    ResponseEntity<ProblemDetail> falhaNoLogin(
            AuthenticationServiceException e) {
        return erroInterno(e);                   // o banco caiu, e não a senha
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> login(AuthenticationException e) {
        ProblemDetail corpo = e instanceof DisabledException
                ? Problemas.usuarioDesativado()
                : Problemas.credenciaisInvalidas();
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer").body(corpo);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegado(AccessDeniedException e) {
        return Problemas.acessoNegado();
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> travaOcupada(
            PessimisticLockingFailureException e) {
        recursosOcupados.increment();
        if (!"55P03".equals(sqlState(e))) {      // 40P01 (deadlock): defeito
            log.warn("Falha de trava inesperada", e);
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Problemas.recursoOcupado());
    }

    private static String sqlState(Exception e) {
        return e instanceof NestedRuntimeException n
                && n.getMostSpecificCause() instanceof SQLException causa
                ? causa.getSQLState() : null;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> restricao(DataIntegrityViolationException e) {
        String nome = nomeDaRestricao(e);
        ExcecaoDominio traduzida = nome == null ? null : RESTRICOES.get(nome);
        if (traduzida == null) {
            return erroInterno(e);                     // fk_*, ck_*: defeito
        }
        return dominio(traduzida);
    }

    /** O nome vem no campo estruturado do erro do PostgreSQL, e não do
     *  texto da mensagem, que muda com o SQLState e o idioma do servidor. */
    private static String nomeDaRestricao(DataIntegrityViolationException e) {
        if (e.getMostSpecificCause() instanceof PSQLException causa) {
            ServerErrorMessage erro = causa.getServerErrorMessage();
            return erro == null ? null : erro.getConstraint();
        }
        return null;
    }

    /** Erros de protocolo (404 de rota, 405...) também levam o id. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object corpo,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest req) {
        if (corpo instanceof ProblemDetail p) {
            Problemas.comIdDaRequisicao(p);
        }
        return super.createResponseEntity(corpo, cabecalhos, status, req);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        List<ErroDeCampo> erros = e.getBindingResult().getFieldErrors()
                .stream()
                .map(f -> new ErroDeCampo(f.getField(), f.getDefaultMessage()))
                .sorted(Comparator.comparing(ErroDeCampo::campo))
                .toList();
        return ResponseEntity.badRequest()
                .body(Problemas.requisicaoInvalida(erros));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest()
                .body(Problemas.requisicaoInvalida(motivoDoCorpo(e)));
    }

    /** O que deu errado na leitura do corpo, sem nomes de classes Java. */
    private static String motivoDoCorpo(HttpMessageNotReadableException e) {
        if (e.getCause() instanceof UnrecognizedPropertyException u) {
            return "O campo " + u.getPropertyName()
                    + " não faz parte deste pedido.";
        }
        if (e.getCause() instanceof MismatchedInputException m
                && !m.getPath().isEmpty()) {
            String campo = m.getPath().get(m.getPath().size() - 1)
                    .getFieldName();
            return "O campo " + campo + " "
                    + formatoEsperado(m.getTargetType()) + ".";
        }
        if (e.getCause() instanceof JsonProcessingException) {
            return "O corpo não é um JSON válido.";
        }
        return "O corpo da requisição é obrigatório.";
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "O parâmetro " + e.getPropertyName() + " "
                + formatoEsperado(e.getRequiredType()) + ".";
        return ResponseEntity.badRequest()
                .body(Problemas.requisicaoInvalida(detalhe));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(Problemas.requisicaoInvalida(
                "O parâmetro " + e.getParameterName() + " é obrigatório."));
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        List<ErroDeCampo> erros = new ArrayList<>();
        for (var resultado : e.getParameterValidationResults()) {
            String campo = resultado.getMethodParameter().getParameterName();
            for (var erro : resultado.getResolvableErrors()) {
                erros.add(new ErroDeCampo(campo, erro.getDefaultMessage()));
            }
        }
        erros.sort(Comparator.comparing(ErroDeCampo::campo));
        return ResponseEntity.badRequest()
                .body(Problemas.requisicaoInvalida(erros));
    }

    private static String formatoEsperado(Class<?> tipo) {
        if (tipo == OffsetDateTime.class) {
            return "deve ser um instante ISO-8601 com offset,"
                    + " como 2026-12-07T10:00:00-03:00";
        }
        if (tipo == LocalDate.class) {
            return "deve ser uma data no formato AAAA-MM-DD";
        }
        return "tem um valor inválido";
    }

    private static HttpStatus status(Problema p) {
        return switch (p) {                      // sem default: exaustivo
            case RECURSO_NAO_ENCONTRADO -> NOT_FOUND;
            case RESERVA_DE_OUTRO_USUARIO -> FORBIDDEN;
            case EMAIL_JA_CADASTRADO, NOME_DE_SALA_JA_CADASTRADO,
                 CONFLITO_DE_HORARIO, RESERVA_JA_CANCELADA,
                 SALA_COM_RESERVAS_PENDENTES,
                 REDUCAO_DE_CAPACIDADE_RECUSADA,
                 USUARIO_COM_RESERVAS_PENDENTES -> CONFLICT;
            case PERIODO_INCONSISTENTE, DURACAO_FORA_DOS_LIMITES,
                 FORA_DO_HORARIO_DE_FUNCIONAMENTO, SALA_INATIVA,
                 CAPACIDADE_EXCEDIDA, RESERVA_ENCERRADA,
                 RESERVA_EM_ANDAMENTO, AUTODESATIVACAO,
                 ULTIMO_ADMINISTRADOR_ATIVO -> UNPROCESSABLE_ENTITY;
        };
    }

    private static String titulo(Problema p) {
        return switch (p) {
            case RECURSO_NAO_ENCONTRADO -> "Recurso não encontrado";
            case RESERVA_DE_OUTRO_USUARIO -> "Reserva de outro usuário";
            case EMAIL_JA_CADASTRADO -> "E-mail já cadastrado";
            case NOME_DE_SALA_JA_CADASTRADO -> "Nome de sala já cadastrado";
            case CONFLITO_DE_HORARIO -> "Conflito de horário";
            case RESERVA_JA_CANCELADA -> "Reserva já cancelada";
            case SALA_COM_RESERVAS_PENDENTES -> "Sala com reservas pendentes";
            case REDUCAO_DE_CAPACIDADE_RECUSADA ->
                    "Redução de capacidade recusada";
            case USUARIO_COM_RESERVAS_PENDENTES ->
                    "Usuário com reservas pendentes";
            case PERIODO_INCONSISTENTE -> "Período inconsistente";
            case DURACAO_FORA_DOS_LIMITES -> "Duração fora dos limites";
            case FORA_DO_HORARIO_DE_FUNCIONAMENTO ->
                    "Fora do horário de funcionamento";
            case SALA_INATIVA -> "Sala inativa";
            case CAPACIDADE_EXCEDIDA -> "Capacidade da sala excedida";
            case RESERVA_ENCERRADA -> "Reserva encerrada";
            case RESERVA_EM_ANDAMENTO -> "Reserva em andamento";
            case AUTODESATIVACAO -> "Autodesativação não permitida";
            case ULTIMO_ADMINISTRADOR_ATIVO -> "Último administrador ativo";
        };
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> erroInterno(Exception e) {
        log.error("Falha não tratada", e);
        return ResponseEntity.internalServerError()
                .body(Problemas.erroInterno());
    }
}
