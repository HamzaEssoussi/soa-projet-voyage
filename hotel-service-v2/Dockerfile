# ---- Étape 1 : build Maven ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Cache Maven partagé entre les services : chaque dépendance n'est téléchargée qu'une fois
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -ntp package -DskipTests

# ---- Étape 2 : image d'exécution légère ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/quarkus-app/ ./
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "quarkus-run.jar"]
