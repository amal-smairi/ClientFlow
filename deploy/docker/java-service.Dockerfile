FROM eclipse-temurin:17-jre-alpine

RUN addgroup -S crm && adduser -S -G crm crm
WORKDIR /app
ARG JAR_FILE
COPY ${JAR_FILE} /app/app.jar
USER crm
EXPOSE 8080
ENTRYPOINT ["java", "-XX:InitialRAMPercentage=20.0", "-XX:MaxRAMPercentage=60.0", "-jar", "/app/app.jar"]
