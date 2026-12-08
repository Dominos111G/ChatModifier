import json
import os
import urllib.request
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

def create_chart(data, title, color, filename, min_step=1):
    if not data:
        return

    dates = [datetime.fromtimestamp(point[0] / 1000, tz=timezone.utc) for point in data]
    values = [point[1] for point in data]
    current_val = values[-1]

    plt.style.use("dark_background")
    fig, ax = plt.subplots(figsize=(6, 3), dpi=150)
    fig.patch.set_facecolor("#161b22")
    ax.set_facecolor("#161b22")

    ax.plot(dates, values, color=color, linewidth=2.2)
    ax.fill_between(dates, values, color=color, alpha=0.18)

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
    max_val = max(values) if values else 0
    ax.set_ylim(bottom=0, top=max(step, max_val))

    plt.tight_layout()
    plt.savefig(os.path.join(OUT_DIR, filename), format="svg", transparent=False)
    plt.close(fig)

if __name__ == "__main__":
    servers_data = fetch_data("servers")
    players_data = fetch_data("players")

    create_chart(servers_data, "Active Servers", "#1bd96a", "servers.svg", min_step=1)
    create_chart(players_data, "Total Players", "#58a6ff", "players.svg", min_step=1)