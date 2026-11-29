"""Resume JaCoCo sin alterar el alcance del informe HTML/XML original."""
import argparse
from pathlib import Path
from xml.etree import ElementTree as ET

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("report", type=Path, nargs="?", default=Path("app/build/reports/coverage/test/debug/report.xml"))
args = parser.parse_args()
root = ET.parse(args.report).getroot()
logic = {"model", "repository", "network", "viewmodel", "location", "notifications"}
groups = [package for package in root.findall("package") if package.get("name").rsplit("/", 1)[-1] in logic]


def counters(nodes, metric):
    covered = missed = 0
    for node in nodes:
        counter = node.find(f"counter[@type='{metric}']")
        if counter is not None:
            covered += int(counter.get("covered"))
            missed += int(counter.get("missed"))
    total = covered + missed
    return f"{covered}/{total} ({100 * covered / total:.2f}%)" if total else "sin líneas o ramas"


for name, nodes in (("Android completo", [root]), ("Lógica y adaptadores", groups)):
    print(f"{name} | líneas {counters(nodes, 'LINE')} | ramas {counters(nodes, 'BRANCH')}")
for package in groups:
    print(f"{package.get('name')} | líneas {counters([package], 'LINE')} | ramas {counters([package], 'BRANCH')}")
