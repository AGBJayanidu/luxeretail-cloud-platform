# LuxeRetail Inventory Service

Spring Boot REST API for managing products and stock. It is the inventory microservice of the
LuxeRetail Cloud Platform and runs on AWS Elastic Beanstalk.

The Order service calls this API over HTTP to check products, check stock levels and reduce
stock after an order is placed.

## Technologies

- Java 21
- Spring Boot 3.5
- Spring Data JPA
- H2 database (local development)
- PostgreSQL on Amazon RDS (AWS deployment)
- Docker (deployment)
- Swagger UI (springdoc-openapi)
- JUnit 5 and Mockito

## Run locally

1. Open the project in IntelliJ IDEA.
2. Run `InventoryServiceApplication`.
3. Open:
   - API: http://localhost:8081/api/products
   - Swagger UI: http://localhost:8081/swagger-ui.html
   - Health check: http://localhost:8081/actuator/health
   - H2 console: http://localhost:8081/h2-console
     (JDBC URL: `jdbc:h2:mem:inventory`, user: `sa`, password: empty)

The application runs on port 8081 locally because port 8080 is often used by another
service. To use a different port, set the `SERVER_PORT` environment variable.

Run the tests with:

```bash
./mvnw test          # macOS / Linux
.\mvnw.cmd test      # Windows
```

## Run with Docker

```bash
docker build -t inventory-service:1.0 .
docker run --rm -p 8081:8080 -e SERVER_PORT=8080 inventory-service:1.0
```

The container listens on port 8080, so `SERVER_PORT=8080` is required. The same endpoints are
then available at http://localhost:8081.

To run the container against PostgreSQL instead of the in-memory H2 database:

```bash
docker network create inv-net
docker run -d --name inv-db --network inv-net \
  -e POSTGRES_DB=inventory -e POSTGRES_PASSWORD=test postgres:16

docker run --rm -p 8081:8080 --network inv-net \
  -e SERVER_PORT=8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://inv-db:5432/inventory \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=test \
  inventory-service:1.0
```

Remove the test database afterwards with `docker rm -f inv-db` and `docker network rm inv-net`.

## API endpoints

### Products

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/products` | Get all products |
| GET | `/api/products/{id}` | Get one product |
| POST | `/api/products` | Create a product |
| PUT | `/api/products/{id}` | Update a product |
| DELETE | `/api/products/{id}` | Delete a product |

### Stock

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/stocks` | Get all stock records |
| GET | `/api/stocks/{id}` | Get one stock record |
| GET | `/api/stocks/product/{productId}` | Get stock for a product |
| POST | `/api/stocks` | Create a stock record |
| PUT | `/api/stocks/{id}` | Update stock quantity |
| DELETE | `/api/stocks/{id}` | Delete a stock record |

### Example requests

Create a product:

```json
POST /api/products
{
  "sku": "SKU-001",
  "name": "Running Shoe",
  "description": "Lightweight running shoe",
  "category": "Footwear",
  "price": 99.99
}
```

Create stock for that product:

```json
POST /api/stocks
{
  "productId": 1,
  "quantity": 50
}
```

Update the quantity:

```json
PUT /api/stocks/1
{
  "quantity": 35
}
```

## Database

The local configuration uses an in-memory H2 database, so no database setup is needed.

On AWS, the application connects to Amazon RDS for PostgreSQL. The connection settings come from
the `SPRING_DATASOURCE_*` environment variables, and the tables are created automatically by
Hibernate (`spring.jpa.hibernate.ddl-auto=update`).

## Deploying to AWS Elastic Beanstalk

The service is deployed as a Docker image on the Elastic Beanstalk Docker platform. Elastic
Beanstalk builds the image from the `Dockerfile` during deployment, so no image registry is
needed.

### 1. Create the database

1. Open the AWS console and go to **RDS**.
2. Create a PostgreSQL database (the free-tier `db.t3.micro` instance is enough).
3. Set the database name to `inventory`.
4. Note the endpoint, username and password.
5. In the database security group, allow port `5432` from the Elastic Beanstalk EC2 security group.

### 2. Create the Elastic Beanstalk environment

1. Open **Elastic Beanstalk** and create a new application.
2. Platform: **Docker** - "Docker running on 64bit Amazon Linux 2023".
3. Environment type: **Single instance**.
4. Upload the zip file from step 4 as the application version.

### 3. Configure environment properties

In the environment configuration, add these properties:

| Name | Value |
|------|-------|
| `SERVER_PORT` | `8080` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://YOUR-RDS-ENDPOINT:5432/inventory` |
| `SPRING_DATASOURCE_USERNAME` | your RDS username |
| `SPRING_DATASOURCE_PASSWORD` | your RDS password |

The Elastic Beanstalk Docker platform forwards incoming traffic to port 8080 inside the
container, so `SERVER_PORT` must be `8080`. This is different from the Java SE platform, which
uses port 5000.

Forgetting this value is the most common cause of a "Degraded" environment with HTTP 502
responses.

### 4. Build the deployment zip

The zip must contain the files at the top level, not inside a folder. Only the files needed to
build the image are included:

```powershell
Compress-Archive -Path Dockerfile,.dockerignore,pom.xml,src -DestinationPath deploy.zip -Force
```

### 5. Deploy

1. In Elastic Beanstalk, choose **Upload and deploy**.
2. Upload `deploy.zip`.
3. The first deployment takes 5-10 minutes because the image is built on the instance.
4. After deployment, open the environment URL.
5. Check `http://YOUR-ENVIRONMENT.elasticbeanstalk.com/actuator/health`.
6. Swagger UI is available at `http://YOUR-ENVIRONMENT.elasticbeanstalk.com/swagger-ui.html`.

## Known limitations

- The API has no authentication, so it should not be exposed publicly with real data.
- Updating stock is a read-then-write operation. Two orders placed at the same moment can
  overwrite each other's quantity.

## Project structure

```
Dockerfile
.dockerignore
pom.xml
src/main/java/com/luxeretail/inventory/
├── InventoryServiceApplication.java
├── controller/
│   ├── ProductController.java
│   └── StockController.java
├── model/
│   ├── Product.java
│   └── Stock.java
├── repository/
│   ├── ProductRepository.java
│   └── StockRepository.java
└── service/
    ├── ProductService.java
    └── StockService.java
```
