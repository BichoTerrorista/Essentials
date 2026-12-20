# ProGuard rules for the Essentials jar.
#
# Only rename (don't rewrite control flow): a server plugin is called into by Bukkit/Velocity
# through many virtual methods (events, commands, the plugin lifecycle), and the only real goal
# here is to stop a casual decompile of the jar from reading like source code, not to defeat a
# serious reverse engineer. Optimizing bytecode buys little extra secrecy and a real chance of a
# behavior change that only shows up at runtime, on a server, after release.
-dontoptimize

# Don't remove "unused" code either: Bukkit calls much of it by reflection, and the shrinker also
# dropped equals/hashCode of records used as map keys (command cooldowns, tab updates), which
# breaks silently instead of failing at startup. Renaming alone is the protection wanted here.
-dontshrink

# Keep every annotation (Bukkit's @EventHandler and Velocity's @Plugin/@Subscribe are read back
# by reflection), generics and inner-class metadata, and don't record real source file names.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute ""
-keepattributes !LocalVariableTable,!LocalVariableTypeTable

# plugin.yml points at this class by name ("main: essentials.Essentials"); Bukkit loads it with
# Class.forName and needs the public no-arg constructor JavaPlugin requires.
-keep public class essentials.Essentials {
    public <init>();
}

# velocity-plugin.json points at this one the same way; Velocity also reads its @Plugin
# annotation and injects the constructor's parameters (Guice), so the whole shape must stay.
-keep public class essentials.velocity.EssentialsVelocity {
    *;
}

# Compat.create() looks these up as Class.forName("essentials.compat.modern." + simpleName)
# and then calls a specific constructor through reflection (see essentials.compat.Compat):
# both the package/class name and the constructor signature must survive untouched.
-keep class essentials.compat.modern.** {
    <init>(...);
}

# The modern/modern26/velocity classes are not obfuscated (see build.gradle.kts), so whatever of
# the main code they use must keep its name: the Compat interfaces they implement, and the
# channel constants the Velocity half shares with the server half.
-keep class essentials.compat.Compat
-keep interface essentials.compat.Compat$* {
    *;
}
-keep class essentials.lobby.** {
    *;
}

# Bukkit finds and calls the @EventHandler methods by reflection: nothing in the plugin calls
# them, so without this the shrinker removes them as unused (MOTD, spawn on join, ... stop).
-keepclassmembers class * implements org.bukkit.event.Listener {
    @org.bukkit.event.EventHandler <methods>;
}

# Enum.valueOf, EnumMap/EnumSet and enum switches look values() up by name.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

