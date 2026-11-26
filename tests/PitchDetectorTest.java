import com.stilltune.tuner.PitchDetector;
import com.stilltune.tuner.Tuning;
import java.util.Random;

public class PitchDetectorTest {
    static int count;
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); count++; }
    public static void main(String[] args) {
        for (int rate : new int[]{44100,48000}) {
            PitchDetector d = new PitchDetector(rate);
            for (int i=0;i<Tuning.TARGETS.length;i++) {
                for(int cents : new int[]{-35,0,35}) {
                    double expected=Tuning.TARGETS[i]*Math.pow(2,cents/1200.0);
                    short[] frame=new short[PitchDetector.FRAME];
                    Random random=new Random(i*31L+cents);
                    for (int j=0;j<frame.length;j++) {
                        double phase=2*Math.PI*expected*j/rate;
                        double wave=0.28*Math.sin(phase)+0.20*Math.sin(phase*2)+0.10*Math.sin(phase*3);
                        frame[j]=(short)(32767*(wave*Math.exp(-j/(rate*.4))+.005*(random.nextDouble()-.5)));
                    }
                    double measured=d.detect(frame);
                    check(Math.abs(Tuning.cents(measured,expected))<3,"Pitch accuracy: "+rate+" / "+expected+" -> "+measured);
                    check(Tuning.closest(measured)==i,"Auto string selection");
                }
            }
            check(Double.isNaN(d.detect(new short[PitchDetector.FRAME])),"Silence rejected");
            short[] noise=new short[PitchDetector.FRAME]; Random r=new Random(7);
            for(int i=0;i<noise.length;i++)noise[i]=(short)(r.nextInt(12000)-6000);
            check(Double.isNaN(d.detect(noise)),"Noise rejected");
        }
        check(Tuning.cents(110,110)==0,"Exact target");
        check(Math.abs(Tuning.cents(220,110)-1200)<1e-6,"Octave difference");
        System.out.println("Passed "+count+" pitch and tuning assertions.");
    }
}
