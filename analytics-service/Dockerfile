FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY target/analytics-service.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
