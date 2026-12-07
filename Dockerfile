# syntax=docker/dockerfile:1

# ---------- Etapa 1: frontend (React) ----------
FROM node:24-slim AS frontend
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend ./
# O vite.config.ts grava em ../src/main/resources/static
RUN npm run build

# ---------- Etapa 2: backend (Java) ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Dependências primeiro, para aproveitar o cache do Docker quando só o código muda.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
COPY --from=frontend /build/src/main/resources/static src/main/resources/static
RUN mvn -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/app.jar extract --destination /build/extracted

# ---------- Etapa 3: runtime (somente JRE) ----------
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/extracted/lib lib
COPY --from=build /build/extracted/app.jar app.jar
USER app

ENV SPRING_PROFILES_ACTIVE=prod \
    PORT=8080
# Flags para subir rápido em container pequeno (cold start do Cloud Run).
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxRAMPercentage=75 -Xss512k -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
