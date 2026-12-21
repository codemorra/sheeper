// Hooks for the arenas' movement and air: the floating check, the storm's wind, tornado and wall drag, the arena
// boundary's collision, and the water arenas' air loss and vent lift.
function initializeCoreMod() {
  var API = Java.type("net.minecraftforge.coremod.api.ASMAPI");
  var O = Java.type("org.objectweb.asm.Opcodes");
  var List = Java.type("org.objectweb.asm.tree.InsnList");
  var Var = Java.type("org.objectweb.asm.tree.VarInsnNode");
  var Call = Java.type("org.objectweb.asm.tree.MethodInsnNode");
  var Field = Java.type("org.objectweb.asm.tree.FieldInsnNode");

  function invoke(owner, name, desc) {
    return new Call(O.INVOKESTATIC, owner, name, desc, false);
  }
  function check(count, expected, target) {
    if (count !== expected) {
      throw new Error("Arena hook mismatch in " + target + ": " + count + " targets");
    }
  }
  return {
    arena_server_floating_check: {
      target: { type: "CLASS", name: "net.minecraft.server.network.ServerGamePacketListenerImpl" },
      transformer: function (node) {
        var count = 0;
        var owner = String(node.name);
        var player = "Lnet/minecraft/server/level/ServerPlayer;";
        var floating = API.mapField("f_9736_");
        for (var i = 0; i < node.methods.size(); i++) {
          var method = node.methods.get(i);
          if (String(method.name) !== API.mapMethod("m_9933_") || String(method.desc) !== "()V") continue;
          var instructions = method.instructions.toArray();
          for (var j = 0; j < instructions.length; j++) {
            var insn = instructions[j];
            if (insn.getOpcode() !== O.GETFIELD || String(insn.owner) !== owner ||
                String(insn.name) !== floating || String(insn.desc) !== "Z") continue;
            // Use vanilla's reset branch during supported movement without changing the movement-packet checks.
            var code = new List();
            code.add(new Var(O.ALOAD, 0));
            code.add(new Field(O.GETFIELD, owner, API.mapField("f_9743_"), player));
            code.add(invoke("de/codemorra/sheeper/world/ArenaFlightCheck", "shouldCountFloating",
                "(Z" + player + ")Z"));
            method.instructions.insert(insn, code);
            count++;
          }
        }
        check(count, 1, "ServerGamePacketListenerImpl player floating timer");
        return node;
      }
    },
    arena_storm_movement: {
      target: { type: "CLASS", name: "net.minecraft.world.entity.Entity" },
      transformer: function (node) {
        var count = 0;
        for (var i = 0; i < node.methods.size(); i++) {
          var method = node.methods.get(i);
          if (String(method.desc) !== "(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V") continue;
          var code = new List();
          code.add(new Var(O.ALOAD, 0));
          code.add(new Var(O.ALOAD, 1));
          code.add(new Var(O.ALOAD, 2));
          code.add(invoke("de/codemorra/sheeper/world/LightningArenaWind", "applyWind",
              "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"));
          code.add(new Var(O.ASTORE, 2));
          code.add(new Var(O.ALOAD, 0));
          code.add(new Var(O.ALOAD, 1));
          code.add(new Var(O.ALOAD, 2));
          code.add(invoke("de/codemorra/sheeper/world/LightningTornadoMotion", "apply",
              "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"));
          code.add(new Var(O.ASTORE, 2));
          code.add(new Var(O.ALOAD, 0));
          code.add(new Var(O.ALOAD, 1));
          code.add(new Var(O.ALOAD, 2));
          code.add(invoke("de/codemorra/sheeper/world/LightningArenaBoundaryDrag", "limitMovement",
              "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"));
          code.add(new Var(O.ASTORE, 2));
          method.instructions.insert(code);
          count++;
        }
        check(count, 1, "Entity.move storm wind, tornado and wall drag");
        return node;
      }
    },
    arena_boundary_collision: {
      target: { type: "CLASS", name: "net.minecraft.world.entity.Entity" },
      transformer: function (node) {
        var count = 0;
        var vector = "Lnet/minecraft/world/phys/Vec3;";
        var entity = "Lnet/minecraft/world/entity/Entity;";
        for (var i = 0; i < node.methods.size(); i++) {
          var m = node.methods.get(i);
          if (String(m.desc) !== "(" + vector + ")" + vector ||
              (m.access & O.ACC_PRIVATE) === 0) continue;
          var instructions = m.instructions.toArray();
          for (var j = 0; j < instructions.length; j++) {
            var insn = instructions[j];
            if ((insn.getOpcode() === O.INVOKEVIRTUAL || insn.getOpcode() === O.INVOKEINTERFACE) &&
                String(insn.desc) === "(" + entity + "Lnet/minecraft/world/phys/AABB;)Ljava/util/List;") {
              var code = new List();
              code.add(new Var(O.ALOAD, 0));
              code.add(new Var(O.ALOAD, 1));
              code.add(invoke("de/codemorra/sheeper/world/arena/ArenaConfinement", "collisions",
                  "(Ljava/util/List;" + entity + vector + ")Ljava/util/List;"));
              m.instructions.insert(insn, code);
              count++;
            }
          }
        }
        check(count, 1, "Entity.collide entity collision shapes");
        return node;
      }
    },
    arena_water_air_supply: {
      target: { type: "CLASS", name: "net.minecraft.world.entity.LivingEntity" },
      transformer: function (node) {
        var loss = 0;
        for (var i = 0; i < node.methods.size(); i++) {
          var method = node.methods.get(i);
          if (String(method.name) !== API.mapMethod("m_6075_") || String(method.desc) !== "()V") continue;
          var instructions = method.instructions.toArray();
          for (var j = 0; j < instructions.length; j++) {
            var insn = instructions[j];
            if (insn.getOpcode() !== O.INVOKEVIRTUAL || String(insn.desc) !== "(I)I" ||
                String(insn.name) !== API.mapMethod("m_7302_")) continue;
            var code = new List();
            code.add(new Var(O.ALOAD, 0));
            code.add(invoke("de/codemorra/sheeper/world/ArenaWater", "adjustAirLoss",
                "(ILnet/minecraft/world/entity/LivingEntity;)I"));
            method.instructions.insert(insn, code);
            loss++;
          }
        }
        check(loss, 1, "LivingEntity.baseTick air loss");
        return node;
      }
    },
    arena_water_vent_lift: {
      target: { type: "CLASS", name: "net.minecraft.world.entity.LivingEntity" },
      transformer: function (node) {
        var count = 0;
        var vector = "Lnet/minecraft/world/phys/Vec3;";
        for (var i = 0; i < node.methods.size(); i++) {
          var method = node.methods.get(i);
          if (String(method.name) !== API.mapMethod("m_7023_") || String(method.desc) !== "(" + vector + ")V") continue;
          var instructions = method.instructions.toArray();
          for (var j = 0; j < instructions.length; j++) {
            var insn = instructions[j];
            if (insn.getOpcode() !== O.INVOKEVIRTUAL || String(insn.name) !== API.mapMethod("m_20994_") ||
                String(insn.desc) !== "(DZ" + vector + ")" + vector) continue;
            var code = new List();
            code.add(new Var(O.ALOAD, 0));
            code.add(invoke("de/codemorra/sheeper/world/ArenaWater", "applyAirVentLift",
                "(" + vector + "Lnet/minecraft/world/entity/LivingEntity;)" + vector));
            method.instructions.insert(insn, code);
            count++;
          }
        }
        check(count, 2, "LivingEntity.travel fluid movement");
        return node;
      }
    }
  };
}
