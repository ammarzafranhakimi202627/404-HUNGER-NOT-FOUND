FROM eclipse-temurin:21-jdk
WORKDIR /app

COPY src ./src
COPY public ./public
COPY data ./data

RUN javac src/*.java

EXPOSE 8080
# The Gemini API key is provided at runtime via the GEMINI_API_KEY
# environment variable (set in the Render dashboard, or with
# docker run -e GEMINI_API_KEY=...). No key is baked into the image.
CMD ["java", "-Djava.net.preferIPv4Stack=true", "src.Main"]
