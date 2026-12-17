FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
RUN chmod +x gradlew && ./gradlew --no-daemon bootJar
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system hnv && useradd --system --gid hnv hnv
COPY --from=build /workspace/build/libs/hnv-0.0.1-SNAPSHOT.jar /app/hnv.jar
USER hnv
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/hnv.jar"]
