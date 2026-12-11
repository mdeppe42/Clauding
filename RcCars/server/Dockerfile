# RC Flitzer – Mehrspieler-Server (Relay)
#
# Bauen und starten (aus dem Ordner RcCars):
#   docker build -f server/Dockerfile -t rcflitzer-server .
#   docker run -d --name rcflitzer -p 47800:47800 --restart unless-stopped rcflitzer-server
# oder mit Compose:
#   docker compose -f server/docker-compose.yml up -d
#
# Der Server kennt nur Räume und reicht die Daten der Spieler weiter; gerechnet wird auf den Handys.

FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY app/src/main/java/de/rccars/flitzer/core/net/ net/
RUN mkdir -p /out \
 && javac -encoding UTF-8 --release 11 -d /out net/*.java \
 && printf 'Main-Class: de.rccars.flitzer.core.net.RelayMain\n' > /tmp/manifest \
 && jar cfm /relay.jar /tmp/manifest -C /out .

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S rc && adduser -S -G rc rc
COPY --from=build /relay.jar /app/relay.jar
USER rc
ENV PORT=47800 \
    SERVER_NAME="RC Flitzer Server" \
    MAX_ROOMS=200 \
    MAX_CONNECTIONS=400 \
    LAN_DISCOVERY=0
EXPOSE 47800/tcp
HEALTHCHECK --interval=60s --timeout=10s --start-period=15s --retries=3 \
    CMD ["java", "-Xmx16m", "-XX:TieredStopAtLevel=1", "-jar", "/app/relay.jar", "--check"]
CMD ["java", "-Xms16m", "-Xmx96m", "-XX:+UseSerialGC", "-jar", "/app/relay.jar"]
