package com.modtek.surgery;

import com.modtek.ai.AiPersonality;
import com.modtek.ai.PersonalityChipItem;
import com.modtek.core.ModEntities;
import com.modtek.robotics.AiAndroidEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * O corpo robotico e um so: o mesmo que a IA dirige sozinha. Skin, chip, niveis, bateria, mochila e a IA que mora nele vao
 * junto quando o jogador entra (o corpo sai do mundo e fica guardado no jogador) e ficam nele quando o jogador sai.
 */
public final class BodyUnit {
    static final String KEY = "ModTekBodyUnit", KEY_HUMAN_HP = "ModTekHumanHp";

    private BodyUnit() {}

    /** O corpo que o jogador usa agora. Mundo antigo ou Chassi vazio na maca: nasce um corpo padrao. */
    public static CompoundTag of(Player p) {
        CompoundTag pd = p.getPersistentData();
        if (!pd.contains(KEY)) {
            CompoundTag t = new CompoundTag();
            t.putString("AiName", "Unidade-01");
            t.putInt("AiVersion", 1);
            t.putString("Personality", AiPersonality.ANALYST.id);
            t.putBoolean("FromChassis", true);
            pd.put(KEY, t);
        }
        CompoundTag t = pd.getCompound(KEY);
        PlayerBodyState.Skin s = PlayerBodyState.getSkin(p);                         // o que muda enquanto o jogador dirige
        t.putInt("BodyColor", s.body());
        t.putInt("TrimColor", s.trim());
        t.putInt("PrimaryColor", s.primary());
        t.putInt("AccentColor", s.accent());
        t.putInt("SkinStyle", s.style());
        t.putString("Skin", s.tex());
        t.putString("Traits", s.bot().save());
        t.putInt("Energy", RobotBody.battery(p));
        t.putUUID("Owner", p.getUUID());
        return t;
    }

    public static AiPersonality chip(Player p) { return AiPersonality.byId(p.getPersistentData().getCompound(KEY).getString("Personality")); }

    public static int level(Player p) { return AiAndroidEntity.levelOf(p.getPersistentData().getCompound(KEY).getInt("Xp")); }

    /** Corpo pronto para entrar no mundo, igual ao guardado no jogador. Ainda nao foi adicionado. */
    public static AiAndroidEntity build(Player p, Level level) {
        AiAndroidEntity bot = ModEntities.AI_ANDROID.get().create(level);
        CompoundTag t = of(p).copy(), body = p.getPersistentData().getCompound(BodyArmor.KEY_BODY);
        if (!body.isEmpty()) t.put("Parts", body.copy());                                          // o metal vai com o corpo
        bot.readAdditionalSaveData(t);
        return bot;
    }

    /** Guarda no jogador tudo que o corpo e. */
    static void store(Player p, AiAndroidEntity bot) {
        CompoundTag t = new CompoundTag();
        bot.addAdditionalSaveData(t);
        if (t.contains("Parts")) p.getPersistentData().put(BodyArmor.KEY_BODY, t.getCompound("Parts"));
        for (String k : new String[]{"Job", "Task", "Pilot", "Anchor", "Parts", "Reserve"}) t.remove(k);
        p.getPersistentData().put(KEY, t);
        PlayerBodyState.setSkin(p, new PlayerBodyState.Skin(bot.bodyColor(), bot.trimColor(), bot.primaryColor(), bot.accentColor(), bot.skinStyle(), bot.skinId(), bot.traits()));
        RobotBody.setBattery(p, bot.energy());
    }

    /** A mente entra neste corpo: ele some do mundo e o jogador fica com a skin, o chip e a carga dele. */
    public static void enter(ServerPlayer p, AiAndroidEntity bot) {
        float hp = bot.getHealth() / bot.getMaxHealth();
        p.getPersistentData().putFloat(KEY_HUMAN_HP, p.getHealth());
        PlayerBodyState.enterBody(p, null);
        store(p, bot);
        p.setHealth(Math.max(1f, hp * p.getMaxHealth()));
        bot.discard();
    }

    /** A mente sai: o corpo fica de pe ali, com a IA dele no controle. */
    public static AiAndroidEntity leave(Player p, Vec3 at, float yaw) {
        if (p instanceof ServerPlayer sp) BodyForms.end(sp, false);
        AiAndroidEntity bot = build(p, p.level());
        bot.setHealth(Math.max(1f, p.getHealth() / p.getMaxHealth() * bot.getMaxHealth()));
        bot.moveTo(at.x, at.y, at.z, yaw, 0);
        bot.setMode(AiAndroidEntity.MODE_GUARD);
        CompoundTag pd = p.getPersistentData();
        pd.remove(KEY);
        PlayerBodyState.exitBody(p);
        pd.remove(BodyArmor.KEY_BODY);
        if (pd.contains(KEY_HUMAN_HP)) p.setHealth(Math.max(1f, Math.min(pd.getFloat(KEY_HUMAN_HP), p.getMaxHealth())));
        pd.remove(KEY_HUMAN_HP);
        ((ServerLevel) p.level()).addFreshEntity(bot);
        return bot;
    }

    /** A mente sai perto da maca ou da camara: o corpo vai de pe para a cabine da Estacao de Skin ligada a ela, se estiver livre. */
    public static AiAndroidEntity leaveNear(Player p, net.minecraft.core.BlockPos station) {
        AiAndroidEntity bot = leave(p, p.position(), p.getYRot());
        var booth = com.modtek.robotics.AndroidSkinStationBlockEntity.nearest(p.level(), station, com.modtek.robotics.AndroidSkinStationBlockEntity.class);
        if (booth != null && p.level().getBlockEntity(booth) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) be.dock(bot);
        return bot;
    }

    /** Encaixa um chip no corpo em uso. Devolve o chip antigo, ou vazio. */
    public static ItemStack install(Player p, PersonalityChipItem chip, int quality) {
        CompoundTag t = of(p);
        ItemStack old = t.getBoolean("ChipInstalled") ? com.modtek.ai.bench.BenchQuality.put(new ItemStack(AiAndroidEntity.chipItemFor(chip(p))), t.getInt("ChipQ")) : ItemStack.EMPTY;
        t.putString("Personality", chip.personality().id);
        t.putBoolean("ChipInstalled", true);
        t.putInt("ChipQ", quality);
        return old;
    }

    static void copy(CompoundTag from, CompoundTag to) {
        if (from.contains(KEY)) to.put(KEY, from.getCompound(KEY).copy());
        if (from.contains(KEY_HUMAN_HP)) to.putFloat(KEY_HUMAN_HP, from.getFloat(KEY_HUMAN_HP));
    }
}
