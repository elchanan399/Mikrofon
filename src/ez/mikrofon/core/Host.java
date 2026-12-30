package ez.mikrofon.core;
import java.util.List;
/** What the phone provides to the screens. */
public interface Host {
    final class Rec { public String file, name; public int secs; public long when; }
    final class Snd { public String file, name; public short[] pcm; }
    String get(String k, String d); void put(String k, String v);
    boolean running(); void start(); void stop(); Engine engine(); String version();
    /** 0 phone speaker, 1 cable, 2 bluetooth */ int outKind(); String outName(); void openBluetooth(); int delayMs(); /** 0..1 */ float mediaVolume();
    String[] mics(); String mic(); void setMic(String name);
    boolean recording(); int recSecs(); void record(boolean on); List<Rec> recs(); String playing(); void playRec(Rec r); void shareRec(Rec r); void saveRec(Rec r); void deleteRec(Rec r); void recToSound(Rec r);
    List<Snd> sounds(); void addSound(); void deleteSound(Snd s); void playSound(short[] pcm); void playBoard(int i);
    void ask(int code, String title, String text); void toast(String s); void redraw(); void after(int ms); void roomMode(boolean on); void themed();
}
