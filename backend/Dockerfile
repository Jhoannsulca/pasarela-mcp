FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src src
# Las pruebas necesitan Docker (Testcontainers), así que se ejecutan aparte con "mvn verify".
# La caché conserva las dependencias entre construcciones.
RUN --mount=type=cache,id=maven-backend,target=/root/.m2 mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN apk upgrade --no-cache && adduser -D -H app
USER app
COPY --from=build /app/target/pasarela.jar /app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app.jar"]
