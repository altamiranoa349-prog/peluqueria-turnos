# Imagen de la aplicación en dos etapas: se compila con Maven y se ejecuta
# en una imagen chica que solo tiene el JRE (sin Maven, sin código fuente).

# ---------- Etapa 1: compilar ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Primero solo el pom.xml: mientras las dependencias no cambien, Docker reutiliza
# esta capa y no las vuelve a descargar en cada build.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# "package" también corre los tests: si alguno falla, la imagen no se construye.
RUN mvn -B -q package

# ---------- Etapa 2: ejecutar ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# La app corre con un usuario sin privilegios, no como root.
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/target/peluqueria-turnos.jar app.jar
USER app

ENV TZ=America/Argentina/Cordoba
EXPOSE 8080

# Docker marca el contenedor como "healthy" solo si la API responde y la base está accesible.
HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=3 \
    CMD wget -qO- http://localhost:8080/api/salud > /dev/null || exit 1

# MaxRAMPercentage: la JVM ajusta su memoria al límite del contenedor.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
