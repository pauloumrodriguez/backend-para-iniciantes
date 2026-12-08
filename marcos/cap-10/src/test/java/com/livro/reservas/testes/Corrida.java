package com.livro.reservas.testes;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Dispara tarefas em threads separadas, todas no mesmo instante. */
public final class Corrida {

    private Corrida() {
    }

    public static <T> List<T> disparar(List<Callable<T>> tarefas)
            throws Exception {
        int n = tarefas.size();
        ExecutorService threads = Executors.newFixedThreadPool(n);
        CountDownLatch prontas = new CountDownLatch(n);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<T>> futuros = new ArrayList<>();
            for (Callable<T> tarefa : tarefas) {
                futuros.add(threads.submit(() -> {
                    prontas.countDown();          // "estou na linha de largada"
                    largada.await();              // espera o tiro
                    return tarefa.call();
                }));
            }
            prontas.await();                      // todas posicionadas
            largada.countDown();                  // o tiro
            List<T> resultados = new ArrayList<>();
            for (Future<T> f : futuros) {
                resultados.add(f.get(30, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            threads.shutdownNow();
        }
    }
}
