FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY leadfix-backend/pom.xml leadfix-backend/pom.xml
RUN mvn -pl leadfix-backend -am dependency:go-offline
COPY leadfix-backend/src leadfix-backend/src
RUN mvn -pl leadfix-backend -am clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/leadfix-backend/target/leadfix-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --retries=5 CMD wget -qO- http://127.0.0.1:8080/api/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
