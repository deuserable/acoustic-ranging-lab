"""Regression test using synthetic PCM and a TCP peer. No real audio hardware is opened."""
import base64
import csv
import json
from pathlib import Path
import socket
import sys
import tempfile
import threading
import time
import unittest
from unittest.mock import patch

import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'pc'))
from acoustics import FS, TRACK_STEP, TRACK_COUNT, TRACK_CODE, Detector, absolute, track_burst
from audio_io import AnchorAudio
from service import AnchorServer


class MemoryMic(AnchorAudio):
    def __init__(self, room, side):
        self.room,self.side=room,side
        self.cv=threading.Condition()
        self.buffer=np.zeros(FS*10,np.float32)
        self.end=0
        self.gaps=0
        self.out_at=0
        self.out_wave=np.empty(0,np.float32)
        self.route='双声道'

    def play(self,wave,guard=.025):
        return self.room.emit(self.side,wave,guard)

    def silence(self):
        self.room.silence(self.side)

    def close(self):
        if self.side==0:self.room.stop()


class Room:
    def __init__(self):
        self.lock=threading.RLock()
        self.alive=threading.Event()
        self.alive.set()
        self.mics=[MemoryMic(self,i) for i in (0,1)]
        self.events=[[],[]]
        self.drop=False
        self.at=0
        self.worker=threading.Thread(target=self.pump,daemon=True)
        self.worker.start()

    def emit(self,side,wave,guard):
        with self.lock:
            mark=self.at
            for target in (0,1):
                if self.drop and side==1 and target==0:continue
                if side==0 and target==1 and len(wave)==TRACK_COUNT*TRACK_STEP:
                    for k in range(TRACK_COUNT):
                        distance=1+.4*np.sin(np.pi*k/(TRACK_COUNT-1))**2
                        start=mark+round(guard*FS)+k*TRACK_STEP+round(distance*FS/343)
                        self.events[target].append((start,wave[k*TRACK_STEP:(k+1)*TRACK_STEP]*.43,side))
                    continue
                # Local paths 0.20/0.12 m, cross paths 1.00 m.
                samples=(28 if side==0 else 17) if side==target else 140
                gain=.82 if side==target else .43
                self.events[target].append((mark+round(guard*FS)+samples,np.array(wave)*gain,side))
            return mark

    def silence(self,side):
        with self.lock:
            for bucket in self.events:
                bucket[:]=[event for event in bucket if event[2]!=side]

    def pump(self):
        n=240
        rng=np.random.default_rng(42)
        due=time.monotonic()
        while self.alive.is_set():
            with self.lock:
                for idx,mic in enumerate(self.mics):
                    x=rng.normal(0,.0004,n).astype(np.float32)
                    keep=[]
                    for start,wave,side in self.events[idx]:
                        a,b=max(start,self.at),min(self.at+n,start+len(wave))
                        if b>a:x[a-self.at:b-self.at]+=wave[a-start:b-start]
                        if self.at+n<start+len(wave):keep.append((start,wave,side))
                    self.events[idx]=keep
                    mic._callback(x[:,None],np.zeros((n,1),np.float32),n,None,False)
                self.at+=n
            due+=n/FS
            time.sleep(max(0,due-time.monotonic()))

    def stop(self):
        self.alive.clear();self.worker.join(1)


class ProtocolTest(unittest.TestCase):
    def test_unresponsive_phone_releases_listener(self):
        server=AnchorServer(lambda *_:None)
        port=server.listen({},'127.0.0.1',0)
        try:
            with patch('service.HEARTBEAT_INTERVAL',.10), patch('service.PEER_TIMEOUT',.50):
                with socket.create_connection(('127.0.0.1',port),3) as sock, sock.makefile('rb') as stream:
                    sock.settimeout(2)
                    sock.sendall(b'{"t":"hello","v":1,"heartbeat":true}\n')
                    self.assertTrue(json.loads(stream.readline())['heartbeat'])
                    for _ in range(3):
                        self.assertEqual(json.loads(stream.readline())['t'],'ping')
                        sock.sendall(b'{"t":"pong"}\n')
                    while line:=stream.readline():
                        self.assertEqual(json.loads(line)['t'],'ping')
                with socket.create_connection(('127.0.0.1',port),3) as sock, sock.makefile('rb') as stream:
                    sock.settimeout(2)
                    sock.sendall(b'{"t":"hello","v":1}\n')
                    welcome=json.loads(stream.readline())
                    self.assertEqual(welcome['t'],'welcome')
                    self.assertFalse(welcome['heartbeat'])
        finally:
            server.close()
            server.job.join(2)

    def test_pilot_and_tracking(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            rooms=[]
            def audio(config):
                room=Room();rooms.append(room);return room.mics[0]
            events=[]
            server=AnchorServer(lambda name,v:events.append((name,v)),audio,root,root/'clock.json')
            config=dict(input=0,output=0,route='左声道',local_a=.2,local_b=.12,truth=1.,
                        orientation='正对',ms=20,gain=.4)
            port=server.listen(config,'127.0.0.1',0)
            try:
                with socket.create_connection(('127.0.0.1',port),3) as sock:
                    sock.settimeout(8)
                    with sock.makefile('rb') as stream:
                        def send(t,**x): sock.sendall((json.dumps(dict(t=t,**x))+'\n').encode())
                        def recv():return json.loads(stream.readline())
                        send('hello',v=1,device='test')
                        self.assertEqual(recv()['t'],'welcome')
                        for mode in ('pilot','track'):
                            send('start',mode=mode,source='test')
                            m=recv();self.assertEqual(m['t'],'begin')
                            sid=m['sid'];room=rooms[-1];b=room.mics[1]
                            up,down=Detector(20,True),Detector(20,False)
                            start=time.monotonic();valid=0;tracking=0;stopped=False
                            send('started',sid=sid,source='synthetic')
                            while True:
                                m=recv();t=m['t'];r=m.get('r')
                                if t=='end':
                                    send('ended',sid=sid,elapsed=time.monotonic()-start);break
                                if t=='arm':
                                    room.drop=(mode=='pilot' and r==4)
                                    first=b.mark()
                                    send('ready',sid=sid,r=r)
                                    live=threading.Event()
                                    a=b.find(up,first,first+FS,time.monotonic()+1.5,live)
                                    self.assertIsNotNone(a)
                                    issued=b.play(down.cos*.4,.034)
                                    d=b.find(down,issued-96,issued+FS*.5,time.monotonic()+1,live)
                                    self.assertIsNotNone(d)
                                    pcm=b.read(first,b.mark())
                                    trace=base64.b64encode((pcm*32767).astype('<i2').tobytes()).decode() if mode=='pilot' else ''
                                    send('target',sid=sid,r=r,ok=True,start=first,up=a.sample,down=d.sample,
                                         q0=a.score,q1=d.score,pcm=trace)
                                elif t=='track_arm':
                                    if stopped:
                                        continue
                                    first=b.mark()
                                    send('track_ready',sid=sid,r=r)
                                    origin=None
                                    count=m['count'] if r==1 else 22
                                    for k in range(count):
                                        det=Detector(16,True,(2800,3800)) if k==0 else Detector(8,TRACK_CODE[k%len(TRACK_CODE)]=='1')
                                        cen=first if origin is None else origin+k*TRACK_STEP
                                        lo,hi=(first,first+FS) if origin is None else (cen-360,cen+360)
                                        q=b.find(det,lo,hi,time.monotonic()+1,threading.Event())
                                        self.assertIsNotNone(q,f'slot {k}, first {first}, origin {origin}, '
                                                    f'B cursor {b.mark()}, last events {events[-7:]}')
                                        if origin is None:origin=q.sample
                                        send('pulse',sid=sid,r=r,k=k,sample=q.sample,q=q.score)
                                    if count<m['count']:
                                        send('lost',sid=sid,r=r,k=count,reason='synthetic dropout')
                                elif t=='result':
                                    if m['ok']:
                                        valid+=1
                                        truth=(1+.4*np.sin(np.pi*m['k']/(TRACK_COUNT-1))**2) if m['kind']=='track' else 1.
                                        self.assertAlmostEqual(m['d'],truth,delta=.025)
                                        elapsed=time.monotonic()-start
                                        send('shown',sid=sid,r=r,k=m['k'],elapsed=elapsed,hz=valid/elapsed)
                                        if m['kind']=='track': tracking+=1
                                    if mode=='track' and r>=3 and not stopped:
                                        # Recovery must reacquire an absolute fix after lost slot 22.
                                        self.assertTrue(m['ok'])
                                        self.assertEqual(m['kind'],'absolute')
                                        send('stop',sid=sid);stopped=True
                                elif t!='track_end':self.fail(str(m))
                            if mode=='pilot':self.assertEqual(valid,9)
                            else:self.assertGreaterEqual(tracking,118)
                end=time.monotonic()+3
                while server.log and time.monotonic()<end:time.sleep(.02)
                pilot=next(root.glob('*_pilot_*'))
                with (pilot/'rounds.csv').open(encoding='utf-8-sig') as f: rows=list(csv.DictReader(f))
                self.assertEqual(len(rows),10)
                self.assertEqual(len(list(pilot.glob('*.wav'))),20)
                self.assertEqual(rows[3]['valid'],'False')
                summary=json.loads((pilot/'summary.json').read_text(encoding='utf-8'))
                self.assertEqual((summary['valid'],summary['phone_updates']),(9,9))
                self.assertTrue((root/'clock.json').is_file())
                from diagnostics import render
                render(pilot)
                self.assertEqual(len(list((pilot/'diagnostics').glob('*.png'))),10)
                from analyze import analyze
                analyze(root)
                self.assertTrue((root/'统计'/'conditions.csv').is_file())
                self.assertEqual(len(list((root/'统计').glob('*_track_*_distance_time.png'))),1)
                with (root/'统计'/'fps_30s.csv').open(encoding='utf-8-sig') as f:
                    self.assertEqual(list(csv.DictReader(f)),[])
            finally:
                server.close()
                if server.job:server.job.join(4)
                for room in rooms:room.stop()

    def test_empty_session_can_be_analyzed(self):
        from records import Records
        from analyze import analyze
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            config=dict(truth=1.,orientation='正对',ms=20,gain=.4)
            log=Records('stopped','range',config,root)
            log.finish('手动停止')
            analyze(root)
            with (root/'统计'/'conditions.csv').open(encoding='utf-8-sig') as f:
                self.assertEqual(list(csv.DictReader(f)),[])

    def test_earlier_direct_path(self):
        d=Detector(20,True)
        x=np.zeros(3200)
        x[500:500+d.n]+=.45*d.cos
        x[644:644+d.n]+=.7*d.cos
        peak=d.detect(x,0)
        self.assertLess(abs(peak.sample-500),3)
        self.assertAlmostEqual(absolute(0,8000,0,8000,.2,.12),.16)
        self.assertIsNone(d.detect(np.zeros(2000),0))
        burst=track_burst(.4)
        burst[:TRACK_STEP]=0
        self.assertIsNone(Detector(16,True,(2800,3800)).detect(burst[:5*TRACK_STEP],0))


if __name__=='__main__':unittest.main()
