"""Plot the paired recordings and their matched-filter envelopes from a pilot."""
import csv
import json
import logging
from pathlib import Path
import sys
import threading
import wave

import numpy as np
from scipy import signal
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure
from acoustics import FS, Detector


def render(folder):
    folder=Path(folder)
    cfg=json.loads((folder/'settings.json').read_text(encoding='utf-8'))
    ds=[Detector(cfg['ms'],True),Detector(cfg['ms'],False)]
    plotdir=folder/'diagnostics'
    plotdir.mkdir(exist_ok=True)
    with (folder/'rounds.csv').open(encoding='utf-8-sig',newline='') as f:
        rows=list(csv.DictReader(f))
    for row in rows:
        if row['kind']!='absolute':continue
        r=int(row['round'])
        fig=Figure(figsize=(10,5.3),layout='constrained')
        FigureCanvasAgg(fig)
        axes=fig.subplots(2,2)
        for col,side in enumerate(('A','B')):
            ax,match=axes[:,col]
            file=folder/f'{r:02d}_{side}.wav'
            ax.set_title(side+(' / Windows' if col==0 else ' / Android'))
            if not file.is_file():ax.text(.15,.5,'No capture received');continue
            with wave.open(str(file)) as wav:x=np.frombuffer(wav.readframes(wav.getnframes()),dtype='<i2').astype(float)/32768
            ax.plot(np.arange(len(x))/FS,x,lw=.5,color='0.30')
            if len(x)<ds[0].n:continue
            for d,key,style in zip(ds,('up','down'),('-','--')):
                a=signal.correlate(x,d.cos,'valid',method='fft')
                b=signal.correlate(x,d.sin,'valid',method='fft')
                match.plot(np.arange(len(a))/FS,np.hypot(a,b)/d.energy,style,lw=.8,label=key)
                sample=row.get(side.lower()+'_'+key)
                start=row.get(side.lower()+'_wav_start')
                if sample and start:
                    t=(float(sample)-float(start))/FS
                    for panel in (ax,match):panel.axvline(t,color='black',ls=style,lw=.8)
            match.legend();match.set(xlabel='Time in this WAV (s)',ylabel='Match amplitude')
            ax.set_ylabel('PCM amplitude')
        fig.suptitle(f"Round {r:02d}  |  "+('valid' if row['valid']=='True' else 'invalid'))
        fig.savefig(plotdir/f'{r:02d}.png',dpi=125)
        fig.clear()


def start_preview(folder,notify):
    def run():
        try:
            render(folder)
            notify('诊断图已保存')
        except Exception:
            logging.exception('Could not render pilot plots for %s',folder)
            notify('诊断图生成失败，见 README')
    threading.Thread(target=run,name='pilot-diagnostics',daemon=False).start()


if __name__=='__main__':render(sys.argv[1])
