FROM eclipse-temurin:21-jre

WORKDIR /app

COPY target/jenkins-demo-1.0.jar app.jar

EXPOSE 8088

CMD ["java", "-jar", "app.jar"]
