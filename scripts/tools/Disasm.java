import com.android.tools.smali.baksmali.Baksmali;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.MultiDexContainer;
import java.io.File;
import java.util.List;

public class Disasm {
    public static void main(String[] a) throws Exception {
        MultiDexContainer c = DexFileFactory.loadDexContainer(new File(a[0]), new Opcodes(29, 0));
        for (Object name : (List) c.getDexEntryNames()) {
            Object entry = c.getEntry((String) name);
            Object dex = entry.getClass().getMethod("getDexFile").invoke(entry);
            Baksmali.disassembleDexFile((DexBackedDexFile) dex, new File(a[1]), 1, new BaksmaliOptions());
        }
    }
}
