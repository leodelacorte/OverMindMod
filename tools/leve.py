"""
Roda um comando (e todos os filhos) sem deixar o PC INTEIRO passar de 90% de CPU (acordo com o usuario, 2026-12-27: antes era 70%).
Usa nucleos contados: ate 12 dos 16, menos quando os outros programas precisam. Refeito 4 vezes por segundo; some quando o comando acaba.
Uso: python tools/leve.py comando args...   Um leve.py por vez; trabalhos em paralelo vao DENTRO dele. Gradle sempre com --no-daemon.
"""
import ctypes, os, subprocess, sys, time
from ctypes import wintypes as w
N = os.cpu_count(); TETO, MAXIMO = 84, max(1, N * 3 // 4)
k = ctypes.WinDLL("kernel32", use_last_error=True); n = ctypes.WinDLL("ntdll"); Z = ctypes.c_size_t
k.CreateJobObjectW.restype = w.HANDLE; k.CreateJobObjectW.argtypes = [w.LPVOID, w.LPCWSTR]
k.SetInformationJobObject.argtypes = [w.HANDLE, ctypes.c_int, w.LPVOID, w.DWORD]; k.AssignProcessToJobObject.argtypes = [w.HANDLE, w.HANDLE]
k.QueryInformationJobObject.argtypes = [w.HANDLE, ctypes.c_int, w.LPVOID, w.DWORD, w.LPVOID]; n.NtResumeProcess.argtypes = [w.HANDLE]


class Basico(ctypes.Structure): _fields_ = [("a", ctypes.c_int64), ("b", ctypes.c_int64), ("flags", w.DWORD), ("mn", Z), ("mx", Z), ("ativos", w.DWORD), ("afinidade", Z), ("prio", w.DWORD), ("esc", w.DWORD)]
class Conta(ctypes.Structure): _fields_ = [("user", ctypes.c_int64), ("kernel", ctypes.c_int64), ("pu", ctypes.c_int64), ("pk", ctypes.c_int64), ("r", w.DWORD * 4)]


def nucleos(job, q):
    b = Basico(flags=0x10, afinidade=((1 << q) - 1) << (N - q))
    if not k.SetInformationJobObject(job, 2, ctypes.byref(b), ctypes.sizeof(b)): raise ctypes.WinError(ctypes.get_last_error())


def sistema():
    a, b, c = w.FILETIME(), w.FILETIME(), w.FILETIME(); k.GetSystemTimes(ctypes.byref(a), ctypes.byref(b), ctypes.byref(c)); v = lambda f: f.dwHighDateTime << 32 | f.dwLowDateTime
    return v(a), v(b) + v(c)


def meu(job):
    c = Conta(); k.QueryInformationJobObject(job, 1, ctypes.byref(c), ctypes.sizeof(c), None); return c.user + c.kernel


def main():
    job = k.CreateJobObjectW(None, None); nucleos(job, MAXIMO)
    p = subprocess.Popen(sys.argv[1:], creationflags=0x4 | 0x4000)                       # nasce parado e com prioridade baixa
    if not k.AssignProcessToJobObject(job, int(p._handle)): p.kill(); raise ctypes.WinError(ctypes.get_last_error())
    n.NtResumeProcess(int(p._handle)); (i0, t0), m0 = sistema(), meu(job); pico = soma = q = 0; agora = MAXIMO
    while p.poll() is None:
        time.sleep(.25); (i, t), m = sistema(), meu(job); d = max(1, t - t0); tudo, eu = 100 * (1 - (i - i0) / d), 100 * (m - m0) / d; i0, t0, m0 = i, t, m
        c = max(1, min(MAXIMO, int((TETO - max(0, tudo - eu)) * N / 100)))
        if c != agora: nucleos(job, c); agora = c
        pico = max(pico, tudo); soma += tudo; q += 1
    print(f"[leve] PC inteiro: media {soma / max(1, q):.0f}%, pico {pico:.0f}%", file=sys.stderr); sys.exit(p.returncode)


if __name__ == "__main__": main()
