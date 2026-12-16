package com.gamergaming.villagerguardgunners.compat.musketmod;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

class MusketMixinPluginTest {
    @Test
    void requireTheSupportedInstanceMethodBeforeApplyingTheMixin() {
        var type = new ClassNode();
        String descriptor = "(Lnet/minecraft/world/phys/EntityHitResult;)V";
        assertFalse(MusketMixinPlugin.hasImpactMethod(type));
        var method = new MethodNode(Opcodes.ACC_PUBLIC, "onHitEntity", "()V", null, null);
        type.methods.add(method);
        assertFalse(MusketMixinPlugin.hasImpactMethod(type));
        method.desc = descriptor;
        assertTrue(MusketMixinPlugin.hasImpactMethod(type));
        for (int flag : new int[]{Opcodes.ACC_STATIC, Opcodes.ACC_ABSTRACT, Opcodes.ACC_NATIVE}) {
            method.access = flag;
            assertFalse(MusketMixinPlugin.hasImpactMethod(type));
        }
        method.access = Opcodes.ACC_PROTECTED;
        method.name = "m_5790_";
        assertFalse(MusketMixinPlugin.hasImpactMethod(type));
        method.name = "other";
        assertFalse(MusketMixinPlugin.hasImpactMethod(type));
    }
}
