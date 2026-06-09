FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml common/
COPY common/src common/src
COPY api-gateway/pom.xml api-gateway/
COPY ingestion-service/pom.xml ingestion-service/
COPY sensor-service/pom.xml sensor-service/
COPY alert-service/pom.xml alert-service/
COPY notification-service/pom.xml notification-service/
COPY notification-service/src notification-service/src
RUN mvn -N install -DskipTests && \
    mvn -pl common install -DskipTests && \
    mvn -pl notification-service package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/notification-service/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]