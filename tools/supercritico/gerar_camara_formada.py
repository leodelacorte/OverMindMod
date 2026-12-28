"""A forma desta usina agora esta em tools/era2/usinas.py (caldeira). Este arquivo so chama ela (a versao antiga esta no Git)."""
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "era2"))
import usinas  # noqa: E402

if __name__ == "__main__":
    usinas.caldeira()
