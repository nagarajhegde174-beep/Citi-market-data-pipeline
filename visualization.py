import re
import sys
import pandas as pd
import matplotlib.pyplot as plt
import matplotlib.dates as mdates

# Regex to extract timestamp and price from App.java output lines:
# e.g. "Latest : [2026-06-23 13:10:05] DIA price = $289.4500"
LINE_PATTERN = re.compile(
    r"Latest\s*:\s*\[(?P<timestamp>\d{4}-\d{2}-\d{2}\s\d{2}:\d{2}:\d{2})\]\s+"
    r"\w+\s+price\s*=\s*\$(?P<price>[\d.]+)"
)

SYMBOL = "DIA"
DATETIME_FORMAT = "%Y-%m-%d %H:%M:%S"

SAMPLE_OUTPUT = """\
Latest : [2026-06-23 13:00:00] DIA price = $288.1200
Latest : [2026-06-23 13:00:15] DIA price = $288.3500
Latest : [2026-06-23 13:00:30] DIA price = $287.9800
Latest : [2026-06-23 13:00:45] DIA price = $288.6700
Latest : [2026-06-23 13:01:00] DIA price = $289.0100
Latest : [2026-06-23 13:01:15] DIA price = $289.4500
Latest : [2026-06-23 13:01:30] DIA price = $289.2300
Latest : [2026-06-23 13:01:45] DIA price = $289.7800
Latest : [2026-06-23 13:02:00] DIA price = $290.1200
Latest : [2026-06-23 13:02:15] DIA price = $290.3400
"""


def read_raw_output() -> str:
    """Read input from a file argument, stdin, or fall back to sample data."""
    if len(sys.argv) > 1:
        with open(sys.argv[1], "r", encoding="utf-8") as fh:
            return fh.read()
    if not sys.stdin.isatty():
        return sys.stdin.read()
    print("[INFO] No input provided — using sample data.\n")
    return SAMPLE_OUTPUT


def extract_records(raw_text: str) -> list[dict]:
    """Extract (timestamp, price) pairs from raw Java output using regex."""
    return [
        {"timestamp": m.group("timestamp"), "price": m.group("price")}
        for m in LINE_PATTERN.finditer(raw_text)
    ]


def build_dataframe(records: list[dict]) -> pd.DataFrame:
    """Build and clean a Pandas DataFrame from the extracted records."""
    if not records:
        raise ValueError("No matching records found in the input.")

    df = pd.DataFrame(records)
    df["timestamp"] = pd.to_datetime(df["timestamp"], format=DATETIME_FORMAT)
    df["price"] = pd.to_numeric(df["price"], errors="coerce")
    df.dropna(subset=["timestamp", "price"], inplace=True)
    df.sort_values("timestamp", inplace=True)
    df.reset_index(drop=True, inplace=True)
    return df


def plot_price(df: pd.DataFrame) -> None:
    """Plot DIA price over time using a dark-themed Matplotlib chart."""
    prices = df["price"]
    timestamps = df["timestamp"]

    opening_price = prices.iloc[0]
    closing_price = prices.iloc[-1]
    min_price = prices.min()
    max_price = prices.max()
    change = closing_price - opening_price
    change_pct = (change / opening_price) * 100
    line_color = "#00d084" if change >= 0 else "#ff4d4f"

    fig, ax = plt.subplots(figsize=(12, 6))
    fig.patch.set_facecolor("#0d1117")
    ax.set_facecolor("#161b22")

    ax.plot(timestamps, prices, color=line_color, linewidth=2.2, zorder=3, label=f"{SYMBOL} Price")
    ax.fill_between(timestamps, prices, alpha=0.15, color=line_color, zorder=2)
    ax.scatter(timestamps, prices, color=line_color, s=40, zorder=4, edgecolors="#ffffff", linewidths=0.5)

    ax.axhline(y=opening_price, color="#888888", linewidth=1, linestyle="--", alpha=0.6,
               label=f"Session Open  ${opening_price:.2f}")

    ax.annotate(f"  Low\n  ${min_price:.2f}", xy=(timestamps.iloc[prices.idxmin()], min_price),
                color="#ff4d4f", fontsize=8, va="top")
    ax.annotate(f"  High\n  ${max_price:.2f}", xy=(timestamps.iloc[prices.idxmax()], max_price),
                color="#00d084", fontsize=8, va="bottom")

    arrow = "▲" if change >= 0 else "▼"
    ax.set_title(
        f"{SYMBOL}   ${closing_price:.2f}   {arrow} {change:+.2f} ({change_pct:+.2f}%)\n"
        f"Range: ${min_price:.2f} – ${max_price:.2f}   |   {len(df)} data points",
        color="#e6edf3", fontsize=14, pad=14,
    )
    ax.set_xlabel("Time", color="#8b949e", fontsize=11)
    ax.set_ylabel("Price (USD)", color="#8b949e", fontsize=11)
    ax.tick_params(colors="#8b949e", labelsize=9)
    for spine in ax.spines.values():
        spine.set_edgecolor("#30363d")

    ax.xaxis.set_major_formatter(mdates.DateFormatter("%H:%M:%S"))
    fig.autofmt_xdate(rotation=30)
    ax.grid(color="#21262d", linestyle="--", linewidth=0.6, alpha=0.7)
    ax.set_axisbelow(True)
    ax.legend(facecolor="#161b22", edgecolor="#30363d", labelcolor="#e6edf3", fontsize=9)

    plt.tight_layout()
    plt.show()


def main() -> None:
    raw_text = read_raw_output()
    records = extract_records(raw_text)
    print(f"[INFO] Extracted {len(records)} record(s).")

    df = build_dataframe(records)
    print(df.to_string(index=True))

    plot_price(df)


if __name__ == "__main__":
    main()
