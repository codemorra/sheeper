// Guard vanilla block writes and veto destruction before it can create drops.
function initializeCoreMod() {
  var API = Java.type("net.minecraftforge.coremod.api.ASMAPI");
  var O = Java.type("org.objectweb.asm.Opcodes");
  var List = Java.type("org.objectweb.asm.tree.InsnList");
  var Var = Java.type("org.objectweb.asm.tree.VarInsnNode");
  var Call = Java.type("org.objectweb.asm.tree.MethodInsnNode");
  var Insn = Java.type("org.objectweb.asm.tree.InsnNode");
  var Jump = Java.type("org.objectweb.asm.tree.JumpInsnNode");
  var Label = Java.type("org.objectweb.asm.tree.LabelNode");
  var pos = "Lnet/minecraft/core/BlockPos;";
  var state = "Lnet/minecraft/world/level/block/state/BlockState;";
  var entity = "Lnet/minecraft/world/entity/Entity;";
  return {
    arena_block_writes: {
      target: { type: "CLASS", name: "net.minecraft.world.level.Level" },
      transformer: function (node) {
        var setters = 0;
        var destroyers = 0;
        for (var i = 0; i < node.methods.size(); i++) {
          var method = node.methods.get(i);
          var setter = String(method.name) === API.mapMethod("m_6933_") &&
              String(method.desc) === "(" + pos + state + "II)Z";
          var destroyer = String(method.name) === API.mapMethod("m_7740_") &&
              String(method.desc) === "(" + pos + "Z" + entity + "I)Z";
          if (!setter && !destroyer) continue;
          var code = new List();
          var vanilla = new Label();
          code.add(new Var(O.ALOAD, 0));
          code.add(new Var(O.ALOAD, 1));
          code.add(setter ? new Var(O.ALOAD, 2) : new Insn(O.ACONST_NULL));
          code.add(new Call(O.INVOKESTATIC, "de/codemorra/sheeper/world/arena/ArenaProtection",
              "deniesBlockWrite", "(Lnet/minecraft/world/level/Level;" + pos + state + ")Z", false));
          code.add(new Jump(O.IFEQ, vanilla));
          code.add(new Insn(O.ICONST_0));
          code.add(new Insn(O.IRETURN));
          code.add(vanilla);
          method.instructions.insert(code);
          if (setter) setters++;
          if (destroyer) destroyers++;
        }
        if (setters !== 1 || destroyers !== 1) {
          throw new Error("Arena block write hook mismatch: " + setters + " setters, " + destroyers + " destroyers");
        }
        return node;
      }
    }
  };
}
