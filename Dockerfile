FROM eclipse-temurin:21-jdk
WORKDIR /app

COPY src ./src
COPY public ./public
COPY data ./data

RUN javac src/*.java

EXPOSE 8080
CMD ["java", "-Djava.net.preferIPv4Stack=true", "src.Main"]