"""Linux-only: reap exactly the launched PID, retaining that kernel process's lifetime peak RSS."""
import os,subprocess,threading,time
class MeasuredProcess(subprocess.Popen):
    def __init__(self,*a,**kw):
        self._observe_lock=threading.Lock();self.kernelPeakRSSKiB=None
        super().__init__(*a,**kw)
    def _take(self,flags):
        with self._observe_lock:
            if self.returncode is not None:return self.returncode
            try:pid,status,usage=os.wait4(self.pid,flags)
            except InterruptedError:return None
            if not pid:return None
            assert pid==self.pid and usage.ru_maxrss>=0
            self.kernelPeakRSSKiB=int(usage.ru_maxrss);self.returncode=os.waitstatus_to_exitcode(status)
            return self.returncode
    def poll(self):return self._take(os.WNOHANG)
    def wait(self,timeout=None):
        if timeout is None:
            while self._take(0)is None:pass
        else:
            until=time.monotonic()+timeout
            while self._take(os.WNOHANG)is None:
                if time.monotonic()>=until:raise subprocess.TimeoutExpired(self.args,timeout)
                time.sleep(.015)
        return self.returncode
