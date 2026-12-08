FROM eclipse-temurin:21-jdk
WORKDIR /app

COPY src ./src
COPY public ./public
COPY data ./data
COPY config.example.txt ./config.txt

RUN javac src/*.java

EXPOSE 8080
# Override the key at runtime: docker run -e API_KEY=... (or mount a config.txt)
ENV API_KEY_IS_IN_CONFIG_FILE=1
CMD ["java", "-Djava.net.preferIPv4Stack=true", "src.Main"]
