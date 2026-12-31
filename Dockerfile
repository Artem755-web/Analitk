
# =========================
# Stage 1: Build application
# =========================
FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests clean package
  
  
  # =========================
  # Stage 2: Run application
  # =========================
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app
  
  # Create non-root user
RUN groupadd --system spring && \
useradd --system --gid spring spring
  
  # Copy executable Spring Boot JAR
COPY --from=build --chown=spring:spring /app/target/*.jar app.jar
  
  # Run as non-root user
USER spring
  
  # Render web service port
EXPOSE 10000
  
  # Start Spring Boot
CMD ["sh", "-c", "exec java -Dserver.port=${PORT:-10000} -jar /app/app.jar"]
