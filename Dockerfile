# Stage 1: Build React frontend
FROM node:22-alpine AS frontend-builder
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Stage 2: Build Spring Boot JAR with bundled React static assets
FROM eclipse-temurin:21-jdk AS backend-builder
WORKDIR /app/backend
COPY backend/pom.xml backend/mvnw ./
COPY backend/.mvn ./.mvn
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw dependency:go-offline -B
COPY backend/src ./src
RUN rm -rf src/main/resources/static src/main/resources/application-local.yml
COPY --from=frontend-builder /app/frontend/dist ./src/main/resources/static
RUN ./mvnw package -DskipTests -B

# Stage 3: Minimal production runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=backend-builder /app/backend/target/expense-tracker-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-Xmx384m", "-XX:+UseSerialGC", "-jar", "app.jar"]
