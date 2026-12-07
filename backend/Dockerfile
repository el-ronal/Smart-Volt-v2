FROM gradle:8.14.3-jdk21 AS build
WORKDIR /home/gradle/project
COPY --chown=gradle:gradle . .
RUN gradle --no-daemon bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /home/gradle/project/build/libs/smartvolt-backend-0.1.0.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
