# 📈 Citi Market Data Pipeline ~

![Java](https://img.shields.io/badge/Java-17+-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.10+-3776AB?style=for-the-badge&logo=python&logoColor=white)
![Twelve Data](https://img.shields.io/badge/Twelve%20Data-API-00C896?style=for-the-badge&logo=databricks&logoColor=white)

Real-time ETF price poller + dark-themed chart visualizer. Polls **DIA** prices every 15 seconds via the Twelve Data API, buffers records in an in-memory queue, and renders time-series charts using Python/Matplotlib.

---

## 📁 Project Structure

```
citi-market-data-pipeline/
├── App.java           # Java poller — fetches & queues DIA prices every 15s
├── visualization.py   # Python renderer — parses output & plots chart
└── citi.png           # Loan lifecycle UML state machine diagram
```

---

## ⚙️ Setup

**1. Set your Twelve Data API key**
```bash
# Windows
set TWELVE_DATA_API_KEY=your_api_key_here

# macOS / Linux
export TWELVE_DATA_API_KEY=your_api_key_here
```
> Get a free key at [twelvedata.com](https://twelvedata.com/)

**2. Install Python dependencies**
```bash
pip install pandas matplotlib
```

**3. Compile the Java poller**
```bash
javac App.java
```

---

## 🚀 Running

**Run poller only:**
```bash
java App
```

**Pipe live into visualizer:**
```bash
java App | python visualization.py
```

**Visualize from a saved log:**
```bash
java App | tee output.log
python visualization.py output.log
```

**Run visualizer with sample data (no API key needed):**
```bash
python visualization.py
```

---

## 🔄 Loan Lifecycle State Machine

![Loan Lifecycle](citi.png)

Covers states: `Application_Submitted → Under_Review → Approved / Rejected → Disbursed → Active → Delinquent / Paid_Off → Closed`

---

## 📄 License

MIT
