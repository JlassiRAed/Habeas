FROM maven:3.9-eclipse-temurin-23 AS build
WORKDIR /build
COPY . .
RUN mvn -B -q -DskipTests -Djacoco.skip=true package -pl app -am

FROM eclipse-temurin:23-jre
RUN useradd --system --create-home exporter
USER exporter
WORKDIR /home/exporter
COPY --from=build /build/app/target/gdpr-export-app-*-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
