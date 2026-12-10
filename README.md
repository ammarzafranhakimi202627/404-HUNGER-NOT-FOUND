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

## Login Accounts (for testing / demo)

### High Admin
| Username | Password |
|---|---|
| `highadmin` | `umadmin2026` |

### Cafe Admins
| Username | Password | Cafe |
|---|---|---|
| `admin_kk1` | `kk1123` | Kafe KK1 (Tuanku Abdul Rahman) |
| `admin_kk2` | `kk2123` | Kafe KK2 (Tuanku Bahiyah) |
| `admin_kk3` | `kk3123` | Kafe KK3 (Tuanku Kurshiah) |
| `admin_kk4` | `kk4123` | Kafe KK4 (Bestari) |
| `admin_kk5` | `kk5123` | Kafe KK5 (Dayasari) |
| `admin_kk6` | `kk6123` | Kafe KK6 (Ibnu Sina) |
| `admin_kk7` | `kk7123` | Kafe KK7 (Za'ba) |
| `admin_kk8` | `kk8123` | Kafe KK8 (Kinabalu) |
| `admin_kk9` | `kk9123` | Kafe KK9 (Tun Syed Zahiruddin) |
| `admin_kk10` | `kk10123` | Kafe KK10 (Tun Ahmad Zaidi) |
| `admin_kk11` | `kk11123` | Kafe KK11 (Ungku Aziz) |
| `admin_kk12` | `kk12123` | Kafe KK12 (Raja Dr. Nazrin Shah) |
| `admin_kk13` | `kk13123` | Kafe KK13 (Kolej Kediaman Ketiga Belas) |
| `admin_fsktm` | `fsktm123` | Kafe FSKTM |
| `admin_sains` | `sains123` | Kafe Fakulti Sains |
| `admin_eng` | `eng123` | Kafe Fakulti Kejuruteraan |
| `admin_fbec` | `fbec123` | Kafe Fakulti Perniagaan & Ekonomi |
| `admin_heshe` | `heshe123` | He & She Coffee |
| `admin_kps` | `kps123` | Medan Selera KPS |

> **Note:** Students log in with any 8-digit matric number between 25000000 and 26999999 (no password needed). Cafe admin passwords are also stored in `data/cafes.txt`.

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
