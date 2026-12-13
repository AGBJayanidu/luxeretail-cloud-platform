FROM eclipse-temurin:21-jre

WORKDIR /app

COPY target/order-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8082

USER 10001:10001

ENTRYPOINT ["java", "-jar", "app.jar"]
