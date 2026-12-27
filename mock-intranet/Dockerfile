FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src src
# La caché conserva las dependencias entre construcciones.
RUN --mount=type=cache,id=maven-mock-intranet,target=/root/.m2 mvn -q -B package -DskipTests

FROM eclipse-temurin:17-jre-alpine
RUN apk upgrade --no-cache && adduser -D -H app
USER app
COPY --from=build /app/target/mock-intranet.jar /app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app.jar"]
