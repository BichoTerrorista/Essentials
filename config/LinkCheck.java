import java.lang.classfile.*;
import java.lang.classfile.constantpool.*;
import java.lang.reflect.AccessFlag;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Build check for the obfuscated jar (run by the obfuscatedJar task): every reference to an
 * essentials/* class, field or method inside the jar must resolve inside the jar, and every
 * concrete class must implement the abstract methods of the plugin's own supertypes. Catches
 * the unobfuscated parts (compat.modern, velocity) pointing at main-code names ProGuard renamed.
 */
public class LinkCheck {
    record Info(String name, String sup, List<String> itf, Set<String> methods, Set<String> abstracts, Set<String> fields, boolean isAbstract) { }
    static final Map<String, Info> classes = new HashMap<>();

    public static void main(String[] a) throws Exception {
        try (ZipFile zip = new ZipFile(a[0])) {
            for (ZipEntry e : Collections.list(zip.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                ClassModel cm = ClassFile.of().parse(zip.getInputStream(e).readAllBytes());
                Set<String> m = new HashSet<>(), abs = new HashSet<>(), f = new HashSet<>();
                for (MethodModel mm : cm.methods()) {
                    String k = mm.methodName().stringValue() + mm.methodType().stringValue();
                    m.add(k);
                    if (mm.flags().has(AccessFlag.ABSTRACT)) abs.add(k);
                }
                for (FieldModel fm : cm.fields()) f.add(fm.fieldName().stringValue() + ":" + fm.fieldType().stringValue());
                String n = cm.thisClass().asInternalName();
                classes.put(n, new Info(n, cm.superclass().map(ClassEntry::asInternalName).orElse(null),
                        cm.interfaces().stream().map(ClassEntry::asInternalName).toList(), m, abs, f, cm.flags().has(AccessFlag.ABSTRACT) || cm.flags().has(AccessFlag.INTERFACE)));
            }
            Set<String> problems = new TreeSet<>();
            for (ZipEntry e : Collections.list(zip.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                ClassModel cm = ClassFile.of().parse(zip.getInputStream(e).readAllBytes());
                String in = cm.thisClass().asInternalName();
                for (PoolEntry p : cm.constantPool()) {
                    switch (p) {
                        case ClassEntry c -> { String n = c.asInternalName(); if (n.startsWith("essentials/") && !classes.containsKey(n)) problems.add("missing class " + n + " (in " + in + ")"); }
                        case MemberRefEntry r -> {
                            String o = r.owner().asInternalName();
                            if (!o.startsWith("essentials/") || !classes.containsKey(o)) break;
                            boolean field = r instanceof FieldRefEntry;
                            String k = r.name().stringValue() + (field ? ":" : "") + r.type().stringValue();
                            if (!has(o, k, field, new HashSet<>())) problems.add("missing " + (field ? "field " : "method ") + o + "." + k + " (in " + in + ")");
                        }
                        default -> { }
                    }
                }
                // Concrete classes must implement the abstract methods of the plugin's own supertypes.
                Info self = classes.get(in);
                if (!self.isAbstract()) {
                    for (String abs : abstractsOf(in, new HashSet<>())) {
                        if (!implemented(in, abs, new HashSet<>())) problems.add("unimplemented " + abs + " in " + in);
                    }
                }
            }
            problems.forEach(System.out::println);
            System.out.println("LinkCheck: " + classes.size() + " classes, " + problems.size() + " problems");
            if (!problems.isEmpty()) {
                System.exit(1);
            }
        }
    }

    static boolean has(String c, String k, boolean field, Set<String> seen) {
        Info i = classes.get(c);
        if (i == null) return !c.startsWith("essentials/"); // reached a library type: cannot tell, assume fine
        if (!seen.add(c)) return false;
        if (field ? i.fields().contains(k) : i.methods().contains(k)) return true;
        if (i.sup() != null && has(i.sup(), k, field, seen)) return true;
        for (String s : i.itf()) if (has(s, k, field, seen)) return true;
        return false;
    }

    static Set<String> abstractsOf(String c, Set<String> seen) {
        Set<String> out = new HashSet<>();
        Info i = classes.get(c);
        if (i == null || !seen.add(c)) return out;
        out.addAll(i.abstracts());
        if (i.sup() != null) out.addAll(abstractsOf(i.sup(), seen));
        for (String s : i.itf()) out.addAll(abstractsOf(s, seen));
        return out;
    }

    static boolean implemented(String c, String k, Set<String> seen) {
        Info i = classes.get(c);
        if (i == null) return true; // library superclass may implement it
        if (!seen.add(c)) return false;
        if (i.methods().contains(k) && !i.abstracts().contains(k)) return true;
        if (i.sup() != null && implemented(i.sup(), k, seen)) return true;
        for (String s : i.itf()) if (implemented(s, k, seen)) return true; // default methods
        return false;
    }
}