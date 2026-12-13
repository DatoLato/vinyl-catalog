# ---- сборка ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- рантайм ----
FROM eclipse-temurin:21-jre-alpine
RUN adduser -D -u 10001 app
USER app
COPY --from=build /src/target/vinyl-crm-0.1.0.jar /app/app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
