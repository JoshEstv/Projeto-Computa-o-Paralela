#!/usr/bin/env python3
"""Gera as figuras do relatorio a partir dos resumos estatisticos em results/."""

import csv
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

ROOT = Path(__file__).resolve().parent.parent
RESULTS = ROOT / "results"
FIGURES = ROOT / "report" / "figures"

BLUE = "#257de0"
ORANGE = "#f47230"
TEXT = "#191919"
MUTED = "#666666"
GRID = "#e6e6e6"


def read_summary(path):
    with path.open(newline="", encoding="utf-8") as handle:
        return list(csv.DictReader(handle))


def style(ax):
    ax.set_facecolor("white")
    ax.figure.patch.set_facecolor("white")
    ax.grid(axis="y", color=GRID, linewidth=1)
    ax.set_axisbelow(True)
    for side in ("top", "right"):
        ax.spines[side].set_visible(False)
    for side in ("left", "bottom"):
        ax.spines[side].set_color("#b0b0b0")
    ax.tick_params(colors=MUTED, labelsize=9)
    ax.yaxis.label.set_color(MUTED)
    ax.xaxis.label.set_color(MUTED)


def locality_plot():
    rows = read_summary(RESULTS / "locality_summary.csv")
    fig, ax = plt.subplots(figsize=(7.2, 4.4), dpi=160)
    style(ax)

    series = [
        ("sequential", "Sequencial", BLUE),
        ("cache-aware", "Cache-aware", ORANGE),
    ]
    for variant, label, color in series:
        items = sorted(
            (r for r in rows if r["variant"] == variant),
            key=lambda r: int(r["size"]),
        )
        xs = [int(r["size"]) for r in items]
        ys = [float(r["mean_ms"]) for r in items]
        errs = [float(r["ci95_half_ms"]) for r in items]
        ax.errorbar(
            xs, ys, yerr=errs, color=color, linewidth=2, marker="o",
            markersize=6, capsize=3, elinewidth=1.2, label=label,
        )

    ax.set_xscale("log", base=2)
    ax.set_yscale("log")
    ax.set_xlabel("Tamanho do vetor (elementos double)")
    ax.set_ylabel("Tempo medio (ms, escala log)")
    ax.set_title(
        "Localidade: tempo por tamanho de vetor",
        color=TEXT, fontsize=12, loc="left", pad=12,
    )
    ax.text(
        0, 1.02,
        "Media de 35 repeticoes; barras de erro = IC 95% (t de Student)",
        transform=ax.transAxes, color=MUTED, fontsize=8.5,
    )
    ax.set_xticks([16384, 65536, 262144, 1048576, 4194304, 16777216])
    ax.set_xticklabels(["16K", "64K", "256K", "1M", "4M", "16M"])
    ax.legend(frameon=False, loc="upper left", fontsize=9)
    fig.tight_layout()
    fig.savefig(FIGURES / "fig_localidade.png")
    plt.close(fig)


def bar_plot(path, title, subtitle, xlabel, rows, output, color):
    fig, ax = plt.subplots(figsize=(7.2, 4.4), dpi=160)
    style(ax)
    labels = [r["label"] for r in rows]
    means = [float(r["mean"]) for r in rows]
    errs = [float(r["ci"]) for r in rows]
    positions = range(len(rows))
    ax.bar(
        positions, means, yerr=errs, width=0.55, color=color,
        edgecolor="white", linewidth=2, capsize=4,
        error_kw={"elinewidth": 1.2, "ecolor": MUTED},
    )
    for pos, mean, err in zip(positions, means, errs):
        ax.annotate(
            f"{mean:.2f} ms", xy=(pos, mean + err), xytext=(0, 4),
            textcoords="offset points", ha="center", color=TEXT, fontsize=9,
        )
    ax.set_xticks(list(positions))
    ax.set_xticklabels(labels)
    ax.set_xlabel(xlabel)
    ax.set_ylabel("Tempo medio (ms)")
    ax.set_title(title, color=TEXT, fontsize=12, loc="left", pad=12)
    ax.text(
        0, 1.02, subtitle, transform=ax.transAxes, color=MUTED, fontsize=8.5,
    )
    ax.set_ylim(0, max(m + e for m, e in zip(means, errs)) * 1.2)
    fig.tight_layout()
    fig.savefig(FIGURES / output)
    plt.close(fig)


def main():
    FIGURES.mkdir(parents=True, exist_ok=True)
    locality_plot()

    java_rows = read_summary(RESULTS / "java_summary.csv")
    openmp = [
        r for r in java_rows
        if r["variant"] == "openmp" and int(r["size"]) == 16777216
    ]
    bar_plot(
        RESULTS / "java_summary.csv",
        "OpenMP: tempo por numero de threads (16M elementos)",
        "Media de 35 repeticoes; barras de erro = IC 95%",
        "Threads OpenMP",
        [
            {
                "label": r["configuration"].replace("openmp-threads-", ""),
                "mean": r["mean_ms"],
                "ci": r["ci95_half_ms"],
            }
            for r in openmp
        ],
        "fig_openmp.png",
        BLUE,
    )

    mpi_rows = read_summary(RESULTS / "mpi_summary.csv")
    bar_plot(
        RESULTS / "mpi_summary.csv",
        "MPI: tempo por numero de ranks em 3 hospedeiros (16M elementos)",
        "Media de 35 repeticoes; barras de erro = IC 95%",
        "Ranks MPI (3 containers)",
        [
            {
                "label": r["configuration"].replace("mpi-ranks-", "")
                .replace("-hosts-3", " ranks / 3 nos"),
                "mean": r["mean_ms"],
                "ci": r["ci95_half_ms"],
            }
            for r in mpi_rows
        ],
        "fig_mpi.png",
        ORANGE,
    )

    sequential = next(
        r for r in java_rows
        if r["variant"] == "sequential" and int(r["size"]) == 16777216
    )
    cache_aware = next(
        r for r in java_rows if r["variant"] == "cache-aware"
    )
    best_openmp = min(openmp, key=lambda r: float(r["mean_ms"]))
    best_mpi = min(mpi_rows, key=lambda r: float(r["mean_ms"]))
    combined = [
        ("Sequencial", sequential["mean_ms"], sequential["ci95_half_ms"]),
        ("Cache-aware", cache_aware["mean_ms"], cache_aware["ci95_half_ms"]),
        (
            f"OpenMP {best_openmp['configuration'].split('-')[-1]} threads",
            best_openmp["mean_ms"], best_openmp["ci95_half_ms"],
        ),
        (
            f"MPI {best_mpi['configuration'].split('-')[2]} ranks",
            best_mpi["mean_ms"], best_mpi["ci95_half_ms"],
        ),
    ]
    bar_plot(
        RESULTS / "java_summary.csv",
        "Comparacao das variacoes @ 16M elementos",
        "Media de 35 repeticoes; barras de erro = IC 95%",
        "Variacao",
        [
            {"label": label, "mean": mean, "ci": ci}
            for label, mean, ci in combined
        ],
        "fig_comparacao.png",
        BLUE,
    )


if __name__ == "__main__":
    main()
