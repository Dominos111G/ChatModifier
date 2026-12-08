import json
import os
import urllib.request
from collections import defaultdict
from datetime import datetime, timezone
import matplotlib.pyplot as plt
import matplotlib.dates as mdates
import matplotlib.ticker as mticker

PLUGIN_ID = 35942
OUT_DIR = ".github/assets"
os.makedirs(OUT_DIR, exist_ok=True)


def fetch_data(chart_id):
    url = f"https://bstats.org/api/v1/plugins/{PLUGIN_ID}/charts/{chart_id}/data/?maxElements=144"
    req = urllib.request.Request(url, headers={"User-Agent": "bStats-Chart-Generator"})
    with urllib.request.urlopen(req) as resp:
        return json.loads(resp.read().decode("utf-8"))


def aggregate_daily_max(data):
    buckets = defaultdict(list)
    for ts_ms, val in data:
        dt = datetime.fromtimestamp(ts_ms / 1000, tz=timezone.utc)
        day_start = datetime(dt.year, dt.month, dt.day, tzinfo=timezone.utc)
        buckets[day_start].append(val)

    return [(day, max(vals)) for day, vals in sorted(buckets.items())]


def smooth_series(values, window):
    if window <= 1 or len(values) <= 1:
        return values

    smoothed = []
    half = window // 2
    for i in range(len(values)):
        start = max(0, i - half)
        end = min(len(values), i + half + 1)
        chunk = values[start:end]
        smoothed.append(round(sum(chunk) / len(chunk)))
    return smoothed


def create_chart(data, title, color, filename, min_step=1, daily_max=False, smooth_window=1):
    if not data:
        return

    if daily_max:
        daily = aggregate_daily_max(data)
        dates = [d for d, _ in daily]
        values = [v for _, v in daily]
    else:
        dates = [datetime.fromtimestamp(point[0] / 1000, tz=timezone.utc) for point in data]
        values = [point[1] for point in data]

    current_val = values[-1]
    plot_values = smooth_series(values, smooth_window)

    plt.style.use("dark_background")
    fig, ax = plt.subplots(figsize=(6, 3), dpi=150)
    fig.patch.set_facecolor("#161b22")
    ax.set_facecolor("#161b22")

    ax.plot(dates, plot_values, color=color, linewidth=2.2)
    ax.fill_between(dates, plot_values, color=color, alpha=0.18)

    ax.set_title(f"{title}: {current_val}", fontsize=13, fontweight="bold", color="#f0f6fc", pad=12, loc="left")
    ax.grid(True, linestyle="--", alpha=0.15, color="#8b949e")
    ax.spines["top"].set_visible(False)
    ax.spines["right"].set_visible(False)
    ax.spines["left"].set_color("#30363d")
    ax.spines["bottom"].set_color("#30363d")
    ax.tick_params(colors="#8b949e", labelsize=8)

    ax.xaxis.set_major_formatter(mdates.DateFormatter("%d.%m"))

    step = max(1, min_step)
    ax.yaxis.set_major_locator(mticker.MultipleLocator(step))
    ax.yaxis.set_major_formatter(mticker.FormatStrFormatter("%d"))
    max_val = max(plot_values) if plot_values else 0
    ax.set_ylim(bottom=0, top=max(step, max_val))

    plt.tight_layout()
    plt.savefig(os.path.join(OUT_DIR, filename), format="svg", transparent=False)
    plt.close(fig)


if __name__ == "__main__":
    servers_data = fetch_data("servers")
    players_data = fetch_data("players")

    create_chart(
        servers_data,
        "Active Servers",
        "#1bd96a",
        "servers.svg",
        min_step=1,
        daily_max=True,
    )
    create_chart(
        players_data,
        "Total Players",
        "#58a6ff",
        "players.svg",
        min_step=1,
        smooth_window=6,
    )