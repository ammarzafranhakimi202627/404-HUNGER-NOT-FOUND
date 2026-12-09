# KafeCompass (404-HUNGER-NOT-DETECTED)
**Universiti Malaya Campus Cafe & Weekly Budget Advisor**  
WIX1002 Fundamentals of Programming & FOP Hackathon Entry (Track 2: Campus Life & Student Services | UN SDG 2: Zero Hunger)

## Setup Instructions (API Key)
1. Copy `config.example.txt` and rename it to `config.txt` in the project root folder.
2. Open `config.txt` and replace the placeholder with your Gemini API key:
   ```text
   API_KEY=your_gemini_api_key
   ```
   You can get a free Gemini API key from Google AI Studio: https://aistudio.google.com/apikey

## How to Run the Project
Open a terminal (in VS Code: **Terminal > New Terminal**) and make sure you are in the project root folder (the one containing the `src` folder).

### Option 1 — Using the provided script (Windows CMD)
```bat
run.bat
```

### Option 2 — Manual compile and run (works in CMD, PowerShell, or Git Bash)
```bash
javac -d bin src/*.java
java -cp bin src.Main
```

Once running, the app starts a local web server. Open **http://localhost:8080** in your browser to use it.

> **Note:** If you see `java.net.BindException: Address already in use`, an old instance is still running on port 8080. Stop it first (see below), then run again.

## How to Stop the Project
- If the server is running in your terminal, simply press **Ctrl + C** in that terminal.
- If the terminal was closed or the instance is running in the background, kill it by process:
  ```powershell
  # Find the process using port 8080
  netstat -ano | findstr :8080

  # Kill it using the PID shown in the last column (replace 9828 with your PID)
  taskkill /PID 9828 /F
  ```
  Or kill all Java processes at once:
  ```powershell
  taskkill /IM java.exe /F
  ```
