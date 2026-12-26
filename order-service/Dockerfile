# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jre-noble

# Update operating system packages to address security vulnerabilities.
RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get upgrade -y \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Public AWS RDS CA certificates
ADD --chmod=0444 https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem /app/rds-ca.pem

COPY target/order-service-0.0.1-SNAPSHOT.jar app.jar

ENV SERVER_PORT=8082
EXPOSE 8082

USER 10001:10001

ENTRYPOINT ["java", "-jar", "app.jar"]
