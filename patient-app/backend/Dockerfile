# build the jar
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY src/main src/main
RUN ./gradlew bootJar --no-daemon

# run it, without the build tools
FROM eclipse-temurin:21-jre
COPY --from=build /app/build/libs/*-SNAPSHOT.jar /app.jar
USER 1000
ENTRYPOINT ["java", "-jar", "/app.jar"]
