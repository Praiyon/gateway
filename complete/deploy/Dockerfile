# Runs the jar built by deploy.sh; nothing is compiled on the server.
FROM eclipse-temurin:25-jre
RUN useradd --system app
USER app
COPY app.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
