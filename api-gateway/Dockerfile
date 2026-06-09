FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml common/
COPY common/src common/src
COPY notification-service/pom.xml notification-service/
COPY ingestion-service/pom.xml ingestion-service/
COPY sensor-service/pom.xml sensor-service/
COPY alert-service/pom.xml alert-service/
COPY api-gateway/pom.xml api-gateway/
COPY api-gateway/src api-gateway/src
RUN mvn -N install -DskipTests && \
    mvn -pl common install -DskipTests && \
    mvn -pl api-gateway package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/api-gateway/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]