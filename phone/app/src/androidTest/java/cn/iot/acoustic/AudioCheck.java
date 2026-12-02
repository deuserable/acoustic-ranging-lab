package cn.iot.acoustic;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import android.os.SystemClock;

/** Device test for starting a mic and replaying the static AudioTrack twice. */
public class AudioCheck extends Instrumentation {
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }
    @Override public void onStart() {
        Bundle result=new Bundle();
        Sound sound=null;
        int code=Activity.RESULT_CANCELED;
        try {
            sound=new Sound(getTargetContext(),20,.4,"auto");
            long first=sound.mark();
            SystemClock.sleep(160);
            sound.respond();
            SystemClock.sleep(160);
            sound.respond();
            SystemClock.sleep(180);
            if(sound.mark()-first < 4800) throw new AssertionError("AudioRecord did not advance");
            result.putString("check","PASS: continuous AudioRecord and two AudioTrack replies");
            code=Activity.RESULT_OK;
        } catch(Throwable t) {
            result.putString("check",t.toString());
        } finally {
            if(sound!=null)sound.close();
            finish(code,result);
        }
    }
}
