# LuxeRetail Inventory Service

A simple Spring Boot REST API for managing products and stock. This service was built for the
Cloud Computing case study (E-Commerce & Smart Retail) and is deployed on AWS.

## Technologies

- Java 21
- Spring Boot 3.5
- Spring Data JPA
- H2 database (local development)
- PostgreSQL on Amazon RDS (AWS deployment)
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

On AWS, the application connects to Amazon RDS for PostgreSQL. The database tables are created
automatically by Hibernate (`spring.jpa.hibernate.ddl-auto=update`).

## Deploying to AWS Elastic Beanstalk

Docker is not required. The application is deployed as a jar file on the Elastic Beanstalk
Java SE platform.

### 1. Create the database

1. Open the AWS console and go to **RDS**.
2. Create a PostgreSQL database (the free-tier `db.t3.micro` instance is enough).
3. Set the database name to `inventory`.
4. Note the endpoint, username and password.
5. In the database security group, allow port `5432` from the Elastic Beanstalk EC2 security group.

### 2. Create the Elastic Beanstalk environment

1. Open **Elastic Beanstalk** and create a new application.
2. Platform: **Java 21** (Corretto 21) on 64-bit Amazon Linux.
3. Create a web server environment.

### 3. Configure environment properties

In the environment configuration, add these properties:

| Name | Value |
|------|-------|
| `SERVER_PORT` | `5000` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://YOUR-RDS-ENDPOINT:5432/inventory` |
| `SPRING_DATASOURCE_USERNAME` | your RDS username |
| `SPRING_DATASOURCE_PASSWORD` | your RDS password |

Elastic Beanstalk's Java SE platform sends traffic to port 5000 by default.

### 4. Build the application

```bash
./mvnw clean package          # macOS / Linux
.\mvnw.cmd clean package      # Windows
```

This creates `target/application.jar`.

### 5. Create the deployment zip

1. Create a folder called `deploy`.
2. Copy `target/application.jar` into it.
3. Copy the `Procfile` from the project root into it.
4. Zip the **contents** of the folder (the zip should contain `application.jar` and `Procfile`
   at the top level, not inside another folder).

### 6. Deploy

1. In Elastic Beanstalk, choose **Upload and deploy**.
2. Upload the zip file.
3. After deployment, open the environment URL.
4. Check `http://YOUR-ENVIRONMENT.elasticbeanstalk.com/actuator/health`.
5. Swagger UI is available at `http://YOUR-ENVIRONMENT.elasticbeanstalk.com/swagger-ui.html`.

## Project structure

```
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
