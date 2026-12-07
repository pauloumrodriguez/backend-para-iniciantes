# syntax=docker/dockerfile:1

# ---------- Estágio 1: compilação (JDK 21 + Maven) ----------
FROM maven:3.9.16-eclipse-temurin-21-alpine AS compilacao
WORKDIR /build

# 1) Só o pom.xml: esta camada muda quando as dependências mudam.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q dependency:go-offline

# 2) O código: muda a cada commit, e só daqui para baixo é refeito.
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -DskipTests package \
 && java -Djarmode=tools -jar target/reservas-0.0.1-SNAPSHOT.jar \
        extract --layers --destination extraido

# ---------- Estágio 2: execução (só o JRE 21) ----------
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 reservas \
 && adduser -S -H -u 10001 -G reservas reservas
WORKDIR /app

# Camadas da mais estável para a mais volátil.
COPY --from=compilacao /build/extraido/dependencies/ ./
COPY --from=compilacao /build/extraido/spring-boot-loader/ ./
COPY --from=compilacao /build/extraido/snapshot-dependencies/ ./
COPY --from=compilacao /build/extraido/application/ ./

USER reservas
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "-jar", "reservas-0.0.1-SNAPSHOT.jar"]
