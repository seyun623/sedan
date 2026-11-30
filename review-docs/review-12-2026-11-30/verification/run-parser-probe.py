"""Compile unchanged application parsers and run synthetic regression probes.

Usage: python3 run-parser-probe.py --source /path/to/sedan \
  --compiler-lib /path/to/gradle-9.3.1/lib
Exit 1 means a correctness assertion failed; do not interpret as a passing suite.
"""
import argparse
from pathlib import Path
import subprocess
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument('--source', type=Path, required=True)
parser.add_argument('--compiler-lib', type=Path, required=True)
args = parser.parse_args()
folder = Path(__file__).resolve().parent
source = args.source.resolve() / 'app/src/main/java/com/moneyflow/domain/cardimport'
lib = args.compiler_lib.resolve()
stdlib = next(lib.glob('kotlin-stdlib-[0-9]*.jar'))
with tempfile.TemporaryDirectory(prefix='moneyflow-parser-probe-') as tmp:
    classes = Path(tmp) / 'classes'
    cmd = ['java', '-cp', str(lib / '*'), 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',
           '-no-stdlib', '-no-reflect', '-classpath', str(stdlib), '-d', str(classes)]
    cmd += [str(source / f) for f in ('StatementModels.kt', 'TableFileReader.kt', 'TableStatementReader.kt')]
    cmd += [str(folder / f) for f in ('ParserProbe.kt', 'CardType.kt', 'BillTypes.kt')]
    result = subprocess.run(cmd)
    if result.returncode:
        raise SystemExit(result.returncode)
    result = subprocess.run(['java', '-cp', str(classes) + ':' + str(stdlib),
                             'com.moneyflow.domain.cardimport.ParserProbeKt'])
    raise SystemExit(result.returncode)
