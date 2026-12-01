# Etapa 1: compilar el JAR con el wrapper de Maven del proyecto (Java 17)
FROM docker.io/library/eclipse-temurin:17-jdk AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -q clean package -DskipTests

# Etapa 2: imagen liviana solo con el JRE y el JAR
FROM docker.io/library/eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 appuser
COPY --from=build /build/target/ms-asistencia-0.0.1-SNAPSHOT.jar app.jar
USER appuser
EXPOSE 8085
# Todo lo que cambia entre entornos (BD, URLs, Eureka) entra por variables de entorno.
# Ajustado para instancias de 512 MB: deja memoria fuera del heap
ENV JAVA_OPTS="-XX:MaxRAMPercentage=50 -XX:+UseSerialGC -Xss512k"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
