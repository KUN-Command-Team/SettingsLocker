"""コマンドを画面に出ないデスクトップで実行する。Prism の WrapperCommand に指定して、テスト中のゲームを見えなくする。

使い方: python hidden_desktop.py <記録ファイル> <実行ファイル> [引数...]
"""
import ctypes
import subprocess
import sys
from ctypes import wintypes

k32 = ctypes.WinDLL("kernel32", use_last_error=True)
u32 = ctypes.WinDLL("user32", use_last_error=True)


class STARTUPINFO(ctypes.Structure):
    _fields_ = [("cb", wintypes.DWORD), ("lpReserved", wintypes.LPWSTR), ("lpDesktop", wintypes.LPWSTR),
                ("lpTitle", wintypes.LPWSTR)] + \
               [(n, wintypes.DWORD) for n in ("dwX", "dwY", "dwXSize", "dwYSize", "dwXCountChars",
                                              "dwYCountChars", "dwFillAttribute", "dwFlags")] + \
               [("wShowWindow", wintypes.WORD), ("cbReserved2", wintypes.WORD), ("lpReserved2", ctypes.c_void_p),
                ("hStdInput", wintypes.HANDLE), ("hStdOutput", wintypes.HANDLE), ("hStdError", wintypes.HANDLE)]


class PROCESS_INFORMATION(ctypes.Structure):
    _fields_ = [("hProcess", wintypes.HANDLE), ("hThread", wintypes.HANDLE),
                ("dwProcessId", wintypes.DWORD), ("dwThreadId", wintypes.DWORD)]


class BASIC_LIMITS(ctypes.Structure):
    _fields_ = [("PerProcessUserTimeLimit", ctypes.c_int64), ("PerJobUserTimeLimit", ctypes.c_int64),
                ("LimitFlags", wintypes.DWORD), ("MinimumWorkingSetSize", ctypes.c_size_t),
                ("MaximumWorkingSetSize", ctypes.c_size_t), ("ActiveProcessLimit", wintypes.DWORD),
                ("Affinity", ctypes.c_size_t), ("PriorityClass", wintypes.DWORD), ("SchedulingClass", wintypes.DWORD)]


class EXTENDED_LIMITS(ctypes.Structure):
    _fields_ = [("BasicLimitInformation", BASIC_LIMITS), ("IoInfo", ctypes.c_uint64 * 6),
                ("ProcessMemoryLimit", ctypes.c_size_t), ("JobMemoryLimit", ctypes.c_size_t),
                ("PeakProcessMemoryUsed", ctypes.c_size_t), ("PeakJobMemoryUsed", ctypes.c_size_t)]


k32.GetStdHandle.restype = wintypes.HANDLE
k32.CreateJobObjectW.restype = wintypes.HANDLE
u32.CreateDesktopW.restype = wintypes.HANDLE


def check(ok):
    if not ok:
        raise ctypes.WinError(ctypes.get_last_error())
    return ok


def main(record, command):
    name = "slk-e2e"
    check(u32.CreateDesktopW(name, None, None, 0, 0x10000000, None))  # GENERIC_ALL
    # ランチャーがこのプロセスを止めたら、ゲームも止まるようにする
    job = check(k32.CreateJobObjectW(None, None))
    limits = EXTENDED_LIMITS()
    limits.BasicLimitInformation.LimitFlags = 0x2000  # KILL_ON_JOB_CLOSE
    check(k32.SetInformationJobObject(wintypes.HANDLE(job), 9, ctypes.byref(limits), ctypes.sizeof(limits)))

    startup = STARTUPINFO()
    startup.cb = ctypes.sizeof(startup)
    startup.lpDesktop = name
    startup.dwFlags = 0x100  # STARTF_USESTDHANDLES
    startup.hStdInput, startup.hStdOutput, startup.hStdError = [k32.GetStdHandle(n) for n in (-10, -11, -12)]
    process = PROCESS_INFORMATION()
    line = ctypes.create_unicode_buffer(subprocess.list2cmdline(command))
    # CREATE_SUSPENDED: ジョブに入れてから動かす
    check(k32.CreateProcessW(None, line, None, None, True, 0x4, None, None,
                             ctypes.byref(startup), ctypes.byref(process)))
    check(k32.AssignProcessToJobObject(wintypes.HANDLE(job), wintypes.HANDLE(process.hProcess)))
    with open(record, "w", encoding="utf-8") as out:
        out.write("pid=%d desktop=%s\n" % (process.dwProcessId, name))
    k32.ResumeThread(wintypes.HANDLE(process.hThread))
    k32.WaitForSingleObject(wintypes.HANDLE(process.hProcess), 0xFFFFFFFF)
    code = wintypes.DWORD()
    k32.GetExitCodeProcess(wintypes.HANDLE(process.hProcess), ctypes.byref(code))
    return code.value


if __name__ == "__main__":
    sys.exit(main(sys.argv[1], sys.argv[2:]))
