package dev.sadecebar.drills.forge;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** SkyBlock id of a stack, and the other way round: a real stack for an id, built from the repo data. */
public final class SkyblockItems {
    private static final List<String> TIERS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    private static ForgeData cachedFor;
    private static Object cachedModels;

    /** Without Hypixel's resource pack its item models do not exist; then the normal item or head is shown. */
    private static final Identifier PAPER = Identifier.withDefaultNamespace("paper"), NONE = Identifier.fromNamespaceAndPath("sadecebar_drills", "none");
    private static ModelManager models() { return Minecraft.getInstance().getModelManager(); }

    private SkyblockItems() {}

    /** The id the way the repo writes it, or null when the stack is not a SkyBlock item. */
    public static String idOf(ItemStack st) {
        if (st == null || st.isEmpty()) return null;
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return null;
        CompoundTag tag = cd.copyTag();
        String id = tag.getString("id").orElse("");
        if (id.isEmpty()) return null;
        if (id.equals("PET")) {
            try {
                JsonObject p = JsonParser.parseString(tag.getString("petInfo").orElse("{}")).getAsJsonObject();
                return p.get("type").getAsString() + ";" + TIERS.indexOf(p.get("tier").getAsString());
            } catch (RuntimeException e) { return null; }
        }
        return id.replace(':', '-');
    }

    /** Red text, whether it is written as a color code or as a style. */
    static boolean isRed(net.minecraft.network.chat.Component c) {
        for (net.minecraft.network.chat.Component p : c.toFlatList()) if (p.getStyle().getColor() != null && p.getStyle().getColor().getValue() == 0xFF5555) return true;
        return false;
    }

    public static boolean known(String id) { return ForgeData.current.item(id) != null || ForgeData.icons().item(id) != null; }

    /** The game cannot make items before the first world or server is joined (new ItemStack throws). Until then every icon is empty. */
    public static boolean ready() { return Items.PAPER.builtInRegistryHolder().areComponentsBound(); }
    public static ItemStack plain(Item item) { return ready() ? new ItemStack(item) : ItemStack.EMPTY; }

    public static ItemStack stack(String id) {
        if (!ready()) return ItemStack.EMPTY;
        ForgeData d = ForgeData.current;
        Object models = models().getItemModel(PAPER); // a new object after every resource reload
        if (d != cachedFor || models != cachedModels) { CACHE.clear(); cachedFor = d; cachedModels = models; }
        return CACHE.computeIfAbsent(id, k -> {
            try { return build(d.item(k) != null ? d.item(k) : ForgeData.icons().item(k), k); }
            catch (Throwable t) { System.err.println("[sadecebar_drills] icon for " + k + " failed: " + t); return new ItemStack(Items.PAPER); }
        });
    }

    /** The icons of the other data files, each with its own map: several lists can be on the screen in the same frame. */
    private static final Map<ForgeData, Map<String, ItemStack>> OTHERS = new java.util.IdentityHashMap<>();
    private static Object othersModels;
    /** The same for items of another data file. */
    public static ItemStack stack(ForgeData d, String id) {
        if (!ready()) return ItemStack.EMPTY;
        Object models = models().getItemModel(PAPER);
        if (models != othersModels || OTHERS.size() > 8) { OTHERS.clear(); othersModels = models; } // more than 8: old data after an update
        return OTHERS.computeIfAbsent(d, k -> new HashMap<>()).computeIfAbsent(id, k -> {
            try { return build(d.item(k), k); }
            catch (Throwable t) { System.err.println("[sadecebar_drills] icon for " + k + " failed: " + t); return new ItemStack(Items.PAPER); }
        });
    }

    private static ItemStack build(ForgeData.ItemInfo i, String id) {
        if (id.equals(ForgeData.COINS)) {
            ItemStack coins = new ItemStack(Items.GOLD_NUGGET);
            coins.set(DataComponents.CUSTOM_NAME, text("\u00a76Coins"));
            return coins;
        }
        if (i == null) {
            ItemStack unknown = new ItemStack(Items.PAPER);
            unknown.set(DataComponents.CUSTOM_NAME, text("\u00a7f" + id));
            return unknown;
        }
        ItemStack st = new ItemStack(baseItem(i.itemId, i.damage));
        CompoundTag tag = new CompoundTag();
        tag.putString("id", i.petInfo.isEmpty() ? id : "PET");
        if (!i.petInfo.isEmpty()) tag.putString("petInfo", i.petInfo);
        st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        st.set(DataComponents.CUSTOM_NAME, text(i.name));
        List<Component> lore = new ArrayList<>();
        for (String l : i.lore) lore.add(text(l));
        st.set(DataComponents.LORE, new ItemLore(lore, lore));
        Identifier model = i.model.isEmpty() ? null : Identifier.tryParse(i.model);
        if (model != null && models().getItemModel(model) != models().getItemModel(NONE)) st.set(DataComponents.ITEM_MODEL, model);
        if (!i.skull.isEmpty()) {
            UUID u = UUID.nameUUIDFromBytes(i.skull.getBytes(StandardCharsets.UTF_8));
            st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(u, "",
                    new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", i.skull))))));
        }
        if (i.color >= 0) st.set(DataComponents.DYED_COLOR, new DyedItemColor(i.color));
        if (i.glint) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        st.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.ATTRIBUTE_MODIFIERS, true).withHidden(DataComponents.DYED_COLOR, true));
        return st;
    }

    /** The repo uses old item names (minecraft:skull + damage 3); the game itself still knows how to translate them. */
    static Item baseItem(String old, int damage) {
        String now = ItemStackTheFlatteningFix.updateItem(old, damage);
        for (String s : new String[]{now, old}) {
            Identifier k = s == null ? null : Identifier.tryParse(s);
            Item it = k == null ? null : BuiltInRegistries.ITEM.getOptional(k).orElse(null);
            if (it != null && it != Items.AIR) return it;
        }
        return Items.PAPER;
    }

    static Component text(String legacy) { return Component.literal(legacy).withStyle(s -> s.withItalic(false)); }
}
