package com.gamergaming.villagerguardgunners.compat.musketmod;

import com.gamergaming.villagerguardgunners.guns.InstalledTargetMixinPlugin;
import java.io.IOException;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

/** Check the optional jar before transforming it. Never load the target class here. */
public final class MusketMixinPlugin extends InstalledTargetMixinPlugin {
    static final String SUPPORTED_VERSION = "1.5.4";
    private static final String IMPACT_DESCRIPTOR = "(Lnet/minecraft/world/phys/EntityHitResult;)V";

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        if (!target.equals("ewewukek.musketmod.BulletEntity")) return false;
        try {
            var mods = LoadingModList.get();
            if (mods == null || mods.getMods().stream().noneMatch(mod -> "musketmod".equals(mod.getModId())
                    && SUPPORTED_VERSION.equals(mod.getVersion().toString()))) return false;
            try (var bytes = getClass().getClassLoader().getResourceAsStream(target.replace('.', '/') + ".class")) {
                if (bytes == null) return false;
                var type = new ClassNode();
                new ClassReader(bytes).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                return hasImpactMethod(type);
            }
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            // Bootstrap reports unsupported installs once and requires the injected marker.
            return false;
        }
    }

    static boolean hasImpactMethod(ClassNode type) {
        return type.methods.stream().anyMatch(method ->
                ("onHitEntity".equals(method.name) || "m_5790_".equals(method.name))
                && IMPACT_DESCRIPTOR.equals(method.desc)
                && (method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0);
    }
}
