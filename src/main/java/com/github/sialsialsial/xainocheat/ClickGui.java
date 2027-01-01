package com.github.sialsialsial.xainocheat;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.init.Items;
import net.minecraft.item.ItemElytra;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.init.Blocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.network.play.client.CPacketEntityAction;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Queue;
import java.util.UUID;

public class ClickGui extends GuiScreen {

    // Settings for modules
    public static abstract class Setting {
        public final String name;
        public Setting(String name) { this.name = name; }
        public abstract int getHeight();
    }

    public static class SliderSetting extends Setting {
        public double value;
        public double defaultValue;
        public final double min, max;
        public boolean dragging = false;
        public SliderSetting(String name, double value, double min, double max) {
            super(name);
            this.value = value;
            this.defaultValue = value;
            this.min = min;
            this.max = max;
        }
        @Override public int getHeight() { return 24; }
    }

    public static class TextFieldSetting extends Setting {
        public String text;
        public String defaultText;
        public boolean focused = false;
        public TextFieldSetting(String name, String text) {
            super(name);
            this.text = text;
            this.defaultText = text;
        }
        @Override public int getHeight() { return 22; }
    }
    
    public static class TextSetting extends Setting {
        public TextSetting(String name) { super(name); }
        @Override public int getHeight() { return 12; }
    }

    public static class BooleanSetting extends Setting {
        public boolean value;
        public boolean defaultValue;
        public BooleanSetting(String name, boolean value) {
            super(name);
            this.value = value;
            this.defaultValue = value;
        }
        @Override public int getHeight() { return 14; }
    }

    public static class ButtonSetting extends Setting {
        public final Runnable action;
        public ButtonSetting(String name, Runnable action) {
            super(name);
            this.action = action;
        }
        @Override public int getHeight() { return 18; }
    }

    // Module
    public static class Module {
        public final String name;
        public final Category category;
        private boolean enabled;
        public final List<Setting> settings = new ArrayList<>();
        public boolean expanded = false;
        public int bind = -1;
        public boolean binding = false;
        public boolean bindPressed = false;

        public Module(String name, Category category) {
            this.name = name;
            this.category = category;
            this.enabled = false;
        }

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean e) {
            this.enabled = e;
            ModuleManager.saveConfig();
        }
        public void toggle() {
            this.enabled = !this.enabled;
            ModuleManager.saveConfig();
        }
    }

    // Category
    public enum Category {
        COMBAT("Combat"),
        MOVEMENT("Movement"),
        RENDER("Render"),
        WORLD("World"),
        PLAYER("Player"),
        NETWORK("Network");

        public final String title;
        Category(String title) { this.title = title; }
    }

    // ModuleManager
    public static class ModuleManager {
        private static final List<Module> modules = new ArrayList<>();
        private static boolean configLoaded = false;
        private static final Map<Category, int[]> panelPositions = new EnumMap<>(Category.class);

        public static void init() {
            if (!modules.isEmpty()) return;

            Module killaura = new Module("KillAura", Category.COMBAT);
            killaura.settings.add(new SliderSetting("Range", 4.0, 1.0, 6.0));
            killaura.settings.add(new BooleanSetting("Players", true));
            killaura.settings.add(new BooleanSetting("Animals", true));
            killaura.settings.add(new BooleanSetting("Monsters", true));
            killaura.settings.add(new BooleanSetting("ArmorStands", false));
            killaura.settings.add(new BooleanSetting("ThroughWalls", false));
            killaura.settings.add(new SliderSetting("Delay", 100.0, 50.0, 500.0));
            add(killaura);

            Module antibot = new Module("AntiBot", Category.COMBAT);
            antibot.settings.add(new BooleanSetting("NotInTabList", true));
            antibot.settings.add(new BooleanSetting("Age", true));
            antibot.settings.add(new SliderSetting("MinAge", 20.0, 0.0, 120.0));
            antibot.settings.add(new BooleanSetting("InvalidGround", true));
            add(antibot);

            Module aimbow = new Module("AimBow", Category.COMBAT);
            aimbow.settings.add(new SliderSetting("Range", 16.0, 1.0, 48.0));
            aimbow.settings.add(new BooleanSetting("Players", true));
            aimbow.settings.add(new BooleanSetting("Animals", true));
            aimbow.settings.add(new BooleanSetting("Monsters", true));
            aimbow.settings.add(new BooleanSetting("ArmorStands", false));
            add(aimbow);

            Module autototem = new Module("AutoTotem", Category.COMBAT);
            autototem.settings.add(new SliderSetting("Delay", 150.0, 0.0, 500.0));
            add(autototem);

            Module fly = new Module("Fly", Category.MOVEMENT);
            fly.settings.add(new SliderSetting("Horizontal Speed", 0.8, 0.1, 3.0));
            fly.settings.add(new SliderSetting("Vertical Speed", 0.5, 0.1, 2.0));
            add(fly);

            Module jumphack = new Module("JumpHack", Category.MOVEMENT);
            jumphack.settings.add(new SliderSetting("Vertical Speed", 0.5, 0.1, 2.0));
            add(jumphack);
            add(new Module("NoFall", Category.MOVEMENT));

            Module elytrafly = new Module("ElytraFly", Category.MOVEMENT);
            elytrafly.settings.add(new SliderSetting("Speed", 1.2, 0.1, 3.0));
            elytrafly.settings.add(new SliderSetting("Vertical Speed", 0.6, 0.1, 2.0));
            add(elytrafly);

            Module icespeed = new Module("IceSpeed", Category.MOVEMENT);
            icespeed.settings.add(new SliderSetting("Speed", 0.98, 0.98, 1.5));
            add(icespeed);

            Module hud = new Module("HUD", Category.RENDER);
            hud.settings.add(new SliderSetting("Text Size", 0.75, 0.50, 1.25));
            hud.settings.add(new SliderSetting("Line Spacing", 1.0, 0.50, 2.00));
            hud.settings.add(new TextSetting("Color"));
            hud.settings.add(new BooleanSetting("Red", false));
            hud.settings.add(new BooleanSetting("Orange", false));
            hud.settings.add(new BooleanSetting("Yellow", false));
            hud.settings.add(new BooleanSetting("Green", false));
            hud.settings.add(new BooleanSetting("Cyan", false));
            hud.settings.add(new BooleanSetting("Blue", false));
            hud.settings.add(new BooleanSetting("Purple", false));
            hud.settings.add(new BooleanSetting("Pink", false));
            hud.settings.add(new BooleanSetting("White", true));
            hud.settings.add(new BooleanSetting("Rainbow", false));
            add(hud);

            Module esp = new Module("ESP", Category.RENDER);
            esp.settings.add(new BooleanSetting("Players", true));
            esp.settings.add(new BooleanSetting("Animals", true));
            esp.settings.add(new BooleanSetting("Monsters", true));
            esp.settings.add(new BooleanSetting("ArmorStands", false));
            esp.settings.add(new BooleanSetting("Items", true));
            esp.settings.add(new BooleanSetting("Arrows", true));
            esp.settings.add(new BooleanSetting("Chests", true));
            add(esp);

            Module trajectory = new Module("Trajectory", Category.RENDER);
            trajectory.settings.add(new BooleanSetting("Bow", true));
            trajectory.settings.add(new BooleanSetting("Pearl", true));
            trajectory.settings.add(new BooleanSetting("Snowball", true));
            trajectory.settings.add(new BooleanSetting("Egg", true));
            trajectory.settings.add(new BooleanSetting("Potion", true));
            trajectory.settings.add(new BooleanSetting("Fishing", true));
            trajectory.settings.add(new SliderSetting("LineWidth", 2.0, 1.0, 5.0));
            trajectory.settings.add(new SliderSetting("MaxPoints", 200.0, 50.0, 500.0));
            add(trajectory);

            Module freecam = new Module("Freecam", Category.RENDER);
            freecam.settings.add(new SliderSetting("Speed", 0.8, 0.1, 3.0));
            freecam.settings.add(new SliderSetting("VerticalSpeed", 0.5, 0.1, 2.0));
            freecam.settings.add(new BooleanSetting("NoClip", true));
            add(freecam);

            add(new Module("FullBright", Category.RENDER));
            add(new Module("Scaffold", Category.WORLD));
            add(new Module("FastUse", Category.WORLD));

            Module autoeat = new Module("AutoEat", Category.PLAYER);
            autoeat.settings.add(new SliderSetting("Threshold", 14.0, 0.0, 20.0));
            autoeat.settings.add(new SliderSetting("Delay", 300.0, 100.0, 1000.0));
            autoeat.settings.add(new TextFieldSetting("Blacklist", "rotten_flesh,spider_eye,chorus_fruit"));
            autoeat.settings.add(new SliderSetting("CheckInterval", 100.0, 50.0, 500.0));
            autoeat.settings.add(new BooleanSetting("EatWhileWalking", false));
            add(autoeat);

            Module autofish = new Module("AutoFish", Category.PLAYER);
            autofish.settings.add(new BooleanSetting("Pause on GUI", true));
            autofish.settings.add(new BooleanSetting("Best Rod", true));
            autofish.settings.add(new BooleanSetting("Smart Cast", true));
            autofish.settings.add(new BooleanSetting("Randomized Aim", false));
            autofish.settings.add(new SliderSetting("Cast Delay", 500.0, 0.0, 3000.0));
            autofish.settings.add(new SliderSetting("Reel Delay", 150.0, 0.0, 1500.0));
            autofish.settings.add(new BooleanSetting("Auto Cast", true));
            autofish.settings.add(new BooleanSetting("Auto Recast", true));
            autofish.settings.add(new BooleanSetting("Auto Reel", true));
            add(autofish);

            Module blink = new Module("Blink", Category.NETWORK);
            blink.settings.add(new BooleanSetting("UseDelay", true));
            blink.settings.add(new SliderSetting("Delay", 1.0, 1.0, 20.0));
            add(blink);

            loadConfig();
        }

        public static void saveConfig() {
            if (!configLoaded) return;
            Properties properties = new Properties();
            for (Map.Entry<Category, int[]> entry : panelPositions.entrySet()) {
                properties.setProperty("panel." + entry.getKey().name() + ".x",
                        Integer.toString(entry.getValue()[0]));
                properties.setProperty("panel." + entry.getKey().name() + ".y",
                        Integer.toString(entry.getValue()[1]));
            }
            for (Module module : modules) {
                properties.setProperty("module." + module.name + ".enabled",
                        Boolean.toString(module.isEnabled()));
                properties.setProperty("module." + module.name + ".bind",
                        Integer.toString(module.bind));
                for (Setting setting : module.settings) {
                    String key = "setting." + module.name + "." + setting.name;
                    if (setting instanceof SliderSetting)
                        properties.setProperty(key, Double.toString(((SliderSetting) setting).value));
                    else if (setting instanceof BooleanSetting)
                        properties.setProperty(key, Boolean.toString(((BooleanSetting) setting).value));
                    else if (setting instanceof TextFieldSetting)
                        properties.setProperty(key, ((TextFieldSetting) setting).text);
                }
            }

            File file = new File(Minecraft.getMinecraft().gameDir, "data0.txt");
            try (FileOutputStream output = new FileOutputStream(file)) {
                properties.store(output, "XainoCheat settings");
            } catch (IOException ignored) {
            }
        }

        private static void loadConfig() {
            File file = new File(Minecraft.getMinecraft().gameDir, "data0.txt");
            Properties properties = new Properties();
            if (file.isFile()) {
                try (FileInputStream input = new FileInputStream(file)) {
                    properties.load(input);
                } catch (IOException ignored) {
                }
            }

            for (Category category : Category.values()) {
                String x = properties.getProperty("panel." + category.name() + ".x");
                String y = properties.getProperty("panel." + category.name() + ".y");
                if (x != null && y != null) {
                    try {
                        panelPositions.put(category, new int[] {
                                Integer.parseInt(x), Integer.parseInt(y)
                        });
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            for (Module module : modules) {
                module.enabled = Boolean.parseBoolean(
                        properties.getProperty("module." + module.name + ".enabled", "false"));
                try {
                    module.bind = Integer.parseInt(
                            properties.getProperty("module." + module.name + ".bind", "-1"));
                } catch (NumberFormatException ignored) {
                    module.bind = -1;
                }
                for (Setting setting : module.settings) {
                    String key = "setting." + module.name + "." + setting.name;
                    String value = properties.getProperty(key);
                    if (value == null) continue;
                    try {
                        if (setting instanceof SliderSetting) {
                            SliderSetting slider = (SliderSetting) setting;
                            slider.value = Math.max(slider.min, Math.min(slider.max, Double.parseDouble(value)));
                        } else if (setting instanceof BooleanSetting) {
                            ((BooleanSetting) setting).value = Boolean.parseBoolean(value);
                        } else if (setting instanceof TextFieldSetting) {
                            ((TextFieldSetting) setting).text = value;
                        }
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            configLoaded = true;
            saveConfig();
        }

        public static int[] getPanelPosition(Category category, int defaultX, int defaultY) {
            int[] position = panelPositions.get(category);
            return position == null ? new int[] { defaultX, defaultY } : position;
        }

        public static void setPanelPosition(Category category, int x, int y) {
            panelPositions.put(category, new int[] { x, y });
        }

        public static void add(Module m) { modules.add(m); }
        public static List<Module> getAll() { return modules; }

        public static List<Module> getByCategory(Category c) {
            List<Module> r = new ArrayList<>();
            for (Module m : modules) if (m.category == c) r.add(m);
            return r;
        }

        public static Module getByName(String name) {
            for (Module m : modules) if (m.name.equals(name)) return m;
            return null;
        }
    }

    // Panel
    private static class Panel {
        final Category category;
        int x, y;
        boolean dragging;
        int dragOffsetX, dragOffsetY;
        boolean expanded = true;

        Panel(Category category, int x, int y) {
            this.category = category;
            this.x = x;
            this.y = y;
        }
    }
    
    private static class SettingsPanel {
        Module module;
        int x, y;
        boolean dragging;
        int dragOffsetX, dragOffsetY;

        SettingsPanel(Module module, int x, int y) {
            this.module = module;
            this.x = x;
            this.y = y;
        }

        int getTotalHeight() {
            int h = 16;
            for (Setting s : module.settings) h += s.getHeight();
            if (!module.settings.isEmpty()) h += 18;
            h += 18 + 12;
            return h;
        }
    }

    private final List<Panel> panels = new ArrayList<>();
    private final List<SettingsPanel> settingsPanels = new ArrayList<>();

    private static final int PANEL_WIDTH = 110;
    private static final int TITLE_HEIGHT = 16;
    private static final int ROW_HEIGHT = 14;
    private static final int SETTINGS_WIDTH = 120;

    @Override
    public void initGui() {
        ModuleManager.init();
        panels.clear();
        settingsPanels.clear();
        int index = 0;
        for (Category c : Category.values()) {
            int defaultX = 20 + (index % 3) * (PANEL_WIDTH + 10);
            int defaultY = 40 + (index / 3) * 170;
            int[] position = ModuleManager.getPanelPosition(c, defaultX, defaultY);
            panels.add(new Panel(c, position[0], position[1]));
            index++;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, 0x66000000);
        for (Panel p : panels) drawPanel(p, mouseX, mouseY);
        for (SettingsPanel sp : settingsPanels) drawSettingsPanel(sp, mouseX, mouseY);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /** Draws all ClickGUI labels with the shared Jupiteroid font atlas. */
    private void drawGuiString(String value, int x, int y, int color, boolean shadow) {
        HUD_FONT.ensureLoaded();
        if (!HUD_FONT.isLoaded()) {
            if (shadow) fontRenderer.drawStringWithShadow(value, x, y, color);
            else fontRenderer.drawString(value, x, y, color);
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.scale(0.5F, 0.5F, 1.0F);
        if (shadow) {
            HUD_FONT.drawString(value, x * 2 + 2, y * 2 + 2, 0x99000000);
        }
        HUD_FONT.drawString(value, x * 2, y * 2, color);
        GlStateManager.popMatrix();
    }

    private void drawPanel(Panel panel, int mouseX, int mouseY) {
        boolean hoverTitle = isHovered(mouseX, mouseY, panel.x, panel.y, PANEL_WIDTH, TITLE_HEIGHT);
        int titleColor = panel.dragging ? 0xFF3A3A3A : (hoverTitle ? 0xFF2E2E2E : 0xFF1F1F1F);
        drawRect(panel.x, panel.y, panel.x + PANEL_WIDTH, panel.y + TITLE_HEIGHT, titleColor);

        drawGuiString(panel.category.title, panel.x + 5, panel.y + 4, 0xFFFFFFFF, true);
        drawGuiString(panel.expanded ? "-" : "+",
                panel.x + PANEL_WIDTH - 12, panel.y + 4, 0xFFAAAAAA, false);

        int y = panel.y + TITLE_HEIGHT;

        if (panel.expanded) {
            for (Module m : ModuleManager.getByCategory(panel.category)) {
                boolean hover = isHovered(mouseX, mouseY, panel.x, y, PANEL_WIDTH, ROW_HEIGHT);
                drawRect(panel.x, y, panel.x + PANEL_WIDTH, y + ROW_HEIGHT,
                        hover ? 0xFF2A2A2A : 0xFF1A1A1A);
                drawRect(panel.x, y, panel.x + 2, y + ROW_HEIGHT,
                        m.isEnabled() ? 0xFF2ECC71 : 0xFF555555);
                drawGuiString(m.name, panel.x + 7, y + 3,
                        m.isEnabled() ? 0xFFFFFFFF : 0xFFAAAAAA, false);
                drawGuiString(m.expanded ? "-" : "+",
                        panel.x + PANEL_WIDTH - 10, y + 3, 0xFFAAAAAA, false);
                y += ROW_HEIGHT;
            }
        }
    }

    private void drawSettingsPanel(SettingsPanel sp, int mouseX, int mouseY) {
        int totalH = sp.getTotalHeight();
        drawRect(sp.x, sp.y, sp.x + SETTINGS_WIDTH, sp.y + totalH, 0xFF151515);
        drawRect(sp.x, sp.y, sp.x + SETTINGS_WIDTH, sp.y + 14, 0xFF202020);
        drawGuiString(sp.module.name + " settings",
                sp.x + 4, sp.y + 3, 0xFFFFFFFF, true);

        int cy = sp.y + 16;
        for (Setting s : sp.module.settings) {
            if (s instanceof TextSetting) {
                drawGuiString(s.name, sp.x + 4, cy + 2, 0xFFCCCCCC, false);
                cy += s.getHeight();
            } else if (s instanceof BooleanSetting) {
                BooleanSetting toggle = (BooleanSetting) s;
                drawRect(sp.x + 4, cy + 2, sp.x + 13, cy + 11,
                        toggle.value ? 0xFF2ECC71 : 0xFF444444);
                drawGuiString(s.name, sp.x + 17, cy + 2, 0xFFCCCCCC, false);
                cy += s.getHeight();
            } else if (s instanceof SliderSetting) {
                SliderSetting slider = (SliderSetting) s;
                drawGuiString(s.name, sp.x + 4, cy, 0xFFCCCCCC, false);
                drawRect(sp.x + 4, cy + 10, sp.x + SETTINGS_WIDTH - 4, cy + 16, 0xFF333333);
                double ratio = (slider.value - slider.min) / (slider.max - slider.min);
                int fillWidth = (int) ((SETTINGS_WIDTH - 8) * ratio);
                drawRect(sp.x + 4, cy + 10, sp.x + 4 + fillWidth, cy + 16, 0xFF2ECC71);
                drawGuiString(String.format("%.2f", slider.value),
                        sp.x + 4, cy + 17, 0xFFFFFFFF, false);
                cy += s.getHeight();
            } else if (s instanceof TextFieldSetting) {
                TextFieldSetting tf = (TextFieldSetting) s;
                drawGuiString(s.name, sp.x + 4, cy, 0xFFCCCCCC, false);
                drawRect(sp.x + 4, cy + 10, sp.x + SETTINGS_WIDTH - 4, cy + 20, 0xFF222222);
                drawGuiString(tf.text + (tf.focused ? "_" : ""),
                        sp.x + 6, cy + 12, 0xFFFFFFFF, false);
                cy += s.getHeight();
            } else if (s instanceof ButtonSetting) {
                boolean btnHover = isHovered(mouseX, mouseY, sp.x + 4, cy + 1, SETTINGS_WIDTH - 8, 14);
                drawRect(sp.x + 4, cy + 1, sp.x + SETTINGS_WIDTH - 4, cy + 15,
                        btnHover ? 0xFF3A3A3A : 0xFF2A2A2A);
                drawGuiString(s.name, sp.x + 8, cy + 4, 0xFFFFFFFF, false);
                cy += s.getHeight();
            }
        }

        if (!sp.module.settings.isEmpty()) {
            boolean resetHover = isHovered(mouseX, mouseY, sp.x + 4, cy + 1, SETTINGS_WIDTH - 8, 14);
            drawRect(sp.x + 4, cy + 1, sp.x + SETTINGS_WIDTH - 4, cy + 15,
                    resetHover ? 0xFF3A3A3A : 0xFF2A2A2A);
            drawGuiString("Reset", sp.x + 8, cy + 4, 0xFFFFFFFF, false);
            cy += 18;
        }

        boolean bindHover = isHovered(mouseX, mouseY, sp.x + 4, cy + 1, SETTINGS_WIDTH - 8, 14);
        drawRect(sp.x + 4, cy + 1, sp.x + SETTINGS_WIDTH - 4, cy + 15,
                bindHover ? 0xFF3A3A3A : 0xFF2A2A2A);
        drawGuiString("Bind", sp.x + 8, cy + 4, 0xFFFFFFFF, false);
        cy += 14;

        String bindText;
        if (sp.module.binding) {
            bindText = "...";
        } else if (sp.module.bind == -1) {
            bindText = "BIND";
        } else {
            bindText = Keyboard.getKeyName(sp.module.bind);
        }
        drawGuiString(bindText, sp.x + 4, cy, 0xFFAAAAAA, false);
        cy += 12;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0 && mouseButton != 1) return;
        for (Module m : ModuleManager.getAll())
            for (Setting s : m.settings)
                if (s instanceof TextFieldSetting) ((TextFieldSetting) s).focused = false;

        for (Panel p : panels) {
            if (isHovered(mouseX, mouseY, p.x, p.y, PANEL_WIDTH, TITLE_HEIGHT)) {
                if (mouseButton == 0) {
                    if (isHovered(mouseX, mouseY, p.x + PANEL_WIDTH - 14, p.y, 14, TITLE_HEIGHT)) {
                        p.expanded = !p.expanded;
                    } else {
                        p.dragging = true;
                        p.dragOffsetX = mouseX - p.x;
                        p.dragOffsetY = mouseY - p.y;
                    }
                }
                return;
            }

            if (!p.expanded) continue;

            int y = p.y + TITLE_HEIGHT;
            for (Module m : ModuleManager.getByCategory(p.category)) {
                if (isHovered(mouseX, mouseY, p.x, y, PANEL_WIDTH, ROW_HEIGHT)) {
                    if (mouseButton == 0) m.toggle();
                    else if (mouseButton == 1) {
                        SettingsPanel existing = null;
                        for (SettingsPanel sp : settingsPanels) {
                            if (sp.module == m) {
                                existing = sp;
                                break;
                            }
                        }
                        if (existing != null) {
                            settingsPanels.remove(existing);
                            m.expanded = false;
                        } else {
                            for (SettingsPanel sp : settingsPanels) {
                                sp.module.expanded = false;
                            }
                            settingsPanels.clear();
                            m.expanded = true;
                            settingsPanels.add(new SettingsPanel(m, p.x + PANEL_WIDTH + 4, y));
                        }
                    }
                    return;
                }
                y += ROW_HEIGHT;
            }
        }
        for (SettingsPanel sp : settingsPanels) {
            if (isHovered(mouseX, mouseY, sp.x, sp.y, SETTINGS_WIDTH, 14)) {
                if (mouseButton == 0) {
                    sp.dragging = true;
                    sp.dragOffsetX = mouseX - sp.x;
                    sp.dragOffsetY = mouseY - sp.y;
                }
                return;
            }

            int cy = sp.y + 16;
            for (Setting s : sp.module.settings) {
                if (s instanceof BooleanSetting) {
                    if (mouseButton == 0 && isHovered(mouseX, mouseY, sp.x + 4, cy, SETTINGS_WIDTH - 8, 14)) {
                        BooleanSetting clicked = (BooleanSetting) s;
                        clicked.value = !clicked.value;
                        if (clicked.value && "HUD".equals(sp.module.name)) {
                            for (Setting other : sp.module.settings) {
                                if (other instanceof BooleanSetting && other != clicked) {
                                    ((BooleanSetting) other).value = false;
                                }
                            }
                        }
                        ModuleManager.saveConfig();
                        return;
                    }
                    cy += s.getHeight();
                } else if (s instanceof SliderSetting) {
                    SliderSetting slider = (SliderSetting) s;
                    if (isHovered(mouseX, mouseY, sp.x + 4, cy + 10, SETTINGS_WIDTH - 8, 6)) {
                        slider.dragging = true;
                        updateSlider(slider, mouseX, sp.x);
                        return;
                    }
                    cy += s.getHeight();
                } else if (s instanceof TextFieldSetting) {
                    TextFieldSetting tf = (TextFieldSetting) s;
                    if (isHovered(mouseX, mouseY, sp.x + 4, cy + 10, SETTINGS_WIDTH - 8, 10)) {
                        tf.focused = true;
                        return;
                    }
                    cy += s.getHeight();
                } else if (s instanceof ButtonSetting) {
                    if (isHovered(mouseX, mouseY, sp.x + 4, cy + 1, SETTINGS_WIDTH - 8, 14)) {
                        if (mouseButton == 0) ((ButtonSetting) s).action.run();
                        return;
                    }
                    cy += s.getHeight();
                } else {
                    cy += s.getHeight();
                }
            }

            if (!sp.module.settings.isEmpty()) {
                if (mouseButton == 0 && isHovered(mouseX, mouseY, sp.x + 4, cy + 1, SETTINGS_WIDTH - 8, 14)) {
                    resetModule(sp.module);
                    return;
                }
                cy += 18;
            }

            if (mouseButton == 0 && isHovered(mouseX, mouseY, sp.x + 4, cy + 1, SETTINGS_WIDTH - 8, 14)) {
                sp.module.binding = true;
                return;
            }
            cy += 14;
        }
    }

    private void resetModule(Module module) {
        for (Setting s : module.settings) {
            if (s instanceof SliderSetting) {
                ((SliderSetting) s).value = ((SliderSetting) s).defaultValue;
            } else if (s instanceof BooleanSetting) {
                ((BooleanSetting) s).value = ((BooleanSetting) s).defaultValue;
            } else if (s instanceof TextFieldSetting) {
                ((TextFieldSetting) s).text = ((TextFieldSetting) s).defaultText;
            }
        }
        ModuleManager.saveConfig();
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        for (Panel p : panels) {
            p.dragging = false;
            ModuleManager.setPanelPosition(p.category, p.x, p.y);
        }
        for (SettingsPanel sp : settingsPanels) sp.dragging = false;
        for (Module m : ModuleManager.getAll())
            for (Setting s : m.settings)
                if (s instanceof SliderSetting) ((SliderSetting) s).dragging = false;
        ModuleManager.saveConfig();
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        for (Panel p : panels) {
            if (p.dragging) {
                p.x = mouseX - p.dragOffsetX;
                p.y = mouseY - p.dragOffsetY;
                ModuleManager.setPanelPosition(p.category, p.x, p.y);
                for (SettingsPanel sp : settingsPanels) {
                    for (Module m : ModuleManager.getByCategory(p.category)) {
                        if (sp.module == m && m.expanded) {
                            int y = p.y + TITLE_HEIGHT;
                            for (Module mm : ModuleManager.getByCategory(p.category)) {
                                if (mm == m) break;
                                y += ROW_HEIGHT;
                            }
                            sp.x = p.x + PANEL_WIDTH + 4;
                            sp.y = y;
                        }
                    }
                }
            }
        }
        for (SettingsPanel sp : settingsPanels) {
            if (sp.dragging) {
                sp.x = mouseX - sp.dragOffsetX;
                sp.y = mouseY - sp.dragOffsetY;
            }
            for (Setting s : sp.module.settings) {
                if (s instanceof SliderSetting && ((SliderSetting) s).dragging) {
                    updateSlider((SliderSetting) s, mouseX, sp.x);
                }
            }
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    private void updateSlider(SliderSetting slider, int mouseX, int panelX) {
        int trackX = panelX + 4;
        int trackWidth = SETTINGS_WIDTH - 8;
        double ratio = (double)(mouseX - trackX) / trackWidth;
        ratio = Math.max(0, Math.min(1, ratio));
        slider.value = slider.min + ratio * (slider.max - slider.min);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        for (Module m : ModuleManager.getAll()) {
            if (m.binding) {
                m.bind = (keyCode == Keyboard.KEY_ESCAPE) ? -1 : keyCode;
                m.binding = false;
                ModuleManager.saveConfig();
                return;
            }
        }
        for (Module m : ModuleManager.getAll()) {
            for (Setting s : m.settings) {
                if (s instanceof TextFieldSetting && ((TextFieldSetting) s).focused) {
                    TextFieldSetting tf = (TextFieldSetting) s;
                    if (keyCode == Keyboard.KEY_BACK) {
                        if (tf.text.length() > 0) tf.text = tf.text.substring(0, tf.text.length() - 1);
                    } else if (keyCode == Keyboard.KEY_RETURN) {
                        tf.focused = false;
                    } else if (ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
                        tf.text += typedChar;
                    }
                    ModuleManager.saveConfig();
                    return;
                }
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    private boolean isHovered(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    public static class TickHandler {

        private final Minecraft mc = Minecraft.getMinecraft();
        private float normalGamma = -1.0F;
        private long lastAttackTime = 0;
        private long lastConfigSave = 0;
        private int lastSlot = -1;
        
        // Added for Scaffold "V2" fix
        private boolean scaffoldSneaking = false;
        private long lastScaffoldPlace = 0;

        // Added for AutoEat
        private long lastAutoEatCheck = 0;
        private boolean autoEating = false;
        private long autoEatStopTime = 0;

        // Added for FreeCam
        public static EntityOtherPlayerMP freecamBody = null;
        private EntityOtherPlayerMP freecamPlayerBody = null;
        private boolean freecamWasActive = false;
        private double freecamMotionX, freecamMotionY, freecamMotionZ;

        // Added for AutoEat (reflection)
        private static java.lang.reflect.Field keyPressedField = null;
        private static java.lang.reflect.Field rightClickDelayField = null;
        private static java.lang.reflect.Method rightClickMouseMethod = null;

        // Added for AntiBot
        private static final Map<UUID, Long> botSpawnTime = new HashMap<>();

        // Added for Blink
        private final Queue<CPacketPlayer> blinkPackets = new LinkedList<>();
        private boolean blinkSending = false;
        private EntityOtherPlayerMP blinkBody = null;
        private long blinkDisableTime = 0;

        // Added for AutoTotem
        private long totemReactionTime = 0;
        private boolean hadTotem = false;

        // AutoFish state
        private long autoFishLastAction = 0L;
        private boolean autoFishHasCast = false;

        private boolean autoFishBiteDetected = false;
        private int autoFishTrackedHookId = -1;
        private long autoFishHookSeenAt = 0L;

        public static void register() {
            MinecraftForge.EVENT_BUS.register(new TickHandler());
        }

        private void setKeyPressed(net.minecraft.client.settings.KeyBinding key, boolean pressed) {
            try {
                if (keyPressedField == null) {
                    keyPressedField = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(
                            net.minecraft.client.settings.KeyBinding.class,
                            "pressed", "field_74513_e");
                    keyPressedField.setAccessible(true);
                }
                keyPressedField.set(key, pressed);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private int getRightClickDelay() {
            try {
                if (rightClickDelayField == null) {
                    rightClickDelayField = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(
                            Minecraft.class, "rightClickDelayTimer", "field_71429_BC");
                    rightClickDelayField.setAccessible(true);
                }
                return (int) rightClickDelayField.get(mc);
            } catch (Exception e) {
                return 4;
            }
        }

        private void callRightClickMouse() {
            try {
                if (rightClickMouseMethod == null) {
                    rightClickMouseMethod = Minecraft.class.getDeclaredMethod("rightClickMouse");
                    rightClickMouseMethod.setAccessible(true);
                }
                rightClickMouseMethod.invoke(mc);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // AntiBot
        private boolean isBot(EntityLivingBase entity) {
            Module antibot = ModuleManager.getByName("AntiBot");
            if (antibot == null || !antibot.isEnabled()) return false;
            if (!(entity instanceof EntityPlayer)) return false;

            EntityPlayer p = (EntityPlayer) entity;
            if (p == mc.player) return false;

            boolean checkNotInTab = true;
            boolean checkAge = true;
            boolean checkInvalidGround = true;
            double minAge = 20.0;
            for (Setting s : antibot.settings) {
                if (s instanceof BooleanSetting) {
                    if (s.name.equals("NotInTabList")) checkNotInTab = ((BooleanSetting) s).value;
                    else if (s.name.equals("Age")) checkAge = ((BooleanSetting) s).value;
                    else if (s.name.equals("InvalidGround")) checkInvalidGround = ((BooleanSetting) s).value;
                } else if (s instanceof SliderSetting && s.name.equals("MinAge")) {
                    minAge = ((SliderSetting) s).value;
                }
            }

            // NotInTabList
            if (checkNotInTab) {
                try {
                    if (mc.getConnection().getPlayerInfo(p.getUniqueID()) == null) {
                        return true;
                    }
                } catch (Exception ignored) {}
            }

            // Age
            if (checkAge) {
                Long spawn = botSpawnTime.get(p.getUniqueID());
                if (spawn == null) {
                    botSpawnTime.put(p.getUniqueID(), System.currentTimeMillis());
                } else {
                    if (System.currentTimeMillis() - spawn < minAge * 50L) {
                        return true;
                    }
                }
            }

            // InvalidGround
            if (checkInvalidGround && p.onGround) {
                BlockPos below = new BlockPos(p.posX, p.posY - 0.1, p.posZ);
                if (mc.world.isAirBlock(below)) {
                    return true;
                }
            }

            return false;
        }

        private void updateBotSpawnTimes() {
            for (Entity e : mc.world.loadedEntityList) {
                if (e instanceof EntityPlayer && e != mc.player) {
                    if (!botSpawnTime.containsKey(e.getUniqueID())) {
                        botSpawnTime.put(e.getUniqueID(), System.currentTimeMillis());
                    }
                }
            }
        }

        // Line of Sight
        private boolean canSee(EntityLivingBase target) {
            Module killaura = ModuleManager.getByName("KillAura");
            if (killaura != null) {
                for (Setting s : killaura.settings)
                    if (s instanceof BooleanSetting && s.name.equals("ThroughWalls"))
                        if (((BooleanSetting) s).value) return true;
            }

            Vec3d eyePos = mc.player.getPositionEyes(1.0F);
            Vec3d targetPos = new Vec3d(
                    target.posX,
                    target.posY + target.height * 0.5,
                    target.posZ
            );
            RayTraceResult hit = mc.world.rayTraceBlocks(eyePos, targetPos, false, true, false);
            return hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK;
        }

        private int findBlockSlot() {
            for (int i = 0; i < 9; i++) {
                ItemStack stack = mc.player.inventory.getStackInSlot(i);
                if (stack != null && stack.getItem() instanceof ItemBlock) {
                    return i;
                }
            }
            for (int i = 9; i < 36; i++) {
                ItemStack stack = mc.player.inventory.getStackInSlot(i);
                if (stack != null && stack.getItem() instanceof ItemBlock) {
                    return i;
                }
            }
            return -1;
        }
        private int findTotemSlot() {
            for (int i = 9; i < 36; i++) {
                ItemStack stack = mc.player.inventory.getStackInSlot(i);
                if (!stack.isEmpty() && stack.getItem() == Items.TOTEM_OF_UNDYING) {
                    return i;
                }
            }
            for (int i = 0; i < 9; i++) {
                ItemStack stack = mc.player.inventory.getStackInSlot(i);
                if (!stack.isEmpty() && stack.getItem() == Items.TOTEM_OF_UNDYING) {
                    return i + 36;
                }
            }
            return -1;
        }

        @SubscribeEvent
        public void onPacketSend(PacketEvent.Send event) {
            Module blink = ModuleManager.getByName("Blink");
            if (blink == null || !blink.isEnabled()) return;
            if (mc.player == null || mc.world == null) return;

            if (event.packet instanceof CPacketPlayer) {
                event.setCanceled(true);
                blinkPackets.add((CPacketPlayer) event.packet);
            }
        }

        // Fix: hide hand in freecam
        @SubscribeEvent
        public void onRenderHand(RenderHandEvent event) {
            Module freecam = ModuleManager.getByName("Freecam");
            if (freecam != null && freecam.isEnabled()) {
                event.setCanceled(true);
            }
        }

        // Added for AutoFish
        private int findBestFishingRodHotbar() {
            int bestSlot = -1;
            int bestScore = Integer.MIN_VALUE;

            for (int slot = 0; slot < 9; slot++) {
                ItemStack stack = mc.player.inventory.getStackInSlot(slot);
                if (stack.isEmpty() || !(stack.getItem() instanceof ItemFishingRod)) continue;

                int score = net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.LUCK_OF_THE_SEA, stack) * 100 + net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.LURE, stack) * 100 + (stack.isItemStackDamageable() ? (stack.getMaxDamage() - stack.getItemDamage()) / 10 : 0);

                if (score > bestScore) {
                    bestScore = score;
                    bestSlot = slot;
                }
            }
            return bestSlot;
        }

        private BlockPos findSmartFishingTarget() {
            BlockPos origin = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;

            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    for (int y = -3; y <= 3; y++) {
                        BlockPos pos = origin.add(x, y, z);

                        if (mc.world.getBlockState(pos).getMaterial() != net.minecraft.block.material.Material.WATER) continue;
                        if (mc.world.getBlockState(pos.up()).getMaterial() == net.minecraft.block.material.Material.WATER) continue;

                        double distance = mc.player.getDistanceSq(
                            pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D);
                        if (distance >= bestDistance) continue;

                        Vec3d eye = mc.player.getPositionEyes(1.0F);
                        Vec3d point = new Vec3d(pos.getX() + 0.5D, pos.getY() + 0.85D, pos.getZ() + 0.5D);
                        RayTraceResult obstruction = mc.world.rayTraceBlocks(eye, point, false, true, false);

                        if (obstruction == null || (obstruction.typeOfHit == RayTraceResult.Type.BLOCK && pos.equals(obstruction.getBlockPos()))) {
                            bestDistance = distance;
                            best = pos;
                        }
                    }
                }
            }
            return best;
        }

        @SubscribeEvent
        public void onAutoFishSound(net.minecraftforge.client.event.sound.PlaySoundEvent event) {
            if (mc.player == null || mc.world == null) {
                return;
            }

            Module autofish = ModuleManager.getByName("AutoFish");
            if (autofish == null || !autofish.isEnabled()) {
                return;
            }

            net.minecraft.client.audio.ISound sound = event.getSound();
            if (sound == null || sound.getSoundLocation() == null) {
                return;
            }

            if (!"entity.bobber.splash".equals(
                    sound.getSoundLocation().getResourcePath())) {
                return;
            }

            net.minecraft.entity.projectile.EntityFishHook hook = mc.player.fishEntity;
            if (hook == null) {
                return;
            }

            if (System.currentTimeMillis() - autoFishHookSeenAt < 1000L) {
                return;
            }

            double dx = sound.getXPosF() - hook.posX;
            double dy = sound.getYPosF() - hook.posY;
            double dz = sound.getZPosF() - hook.posZ;

            if (dx * dx + dy * dy + dz * dz <= 16.0D) {
                autoFishBiteDetected = true;
            }
        }

        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            ModuleManager.init();
            if (mc.player == null || mc.world == null) {
                return;
            }

            updateBotSpawnTimes();

            if (System.currentTimeMillis() - lastConfigSave >= 1000L) {
                ModuleManager.saveConfig();
                lastConfigSave = System.currentTimeMillis();
            }

            // Bind handling
            if (mc.currentScreen == null) {
                for (Module m : ModuleManager.getAll()) {
                    if (m.bind != -1 && Keyboard.isKeyDown(m.bind)) {
                        if (!m.bindPressed) {
                            m.bindPressed = true;
                            m.toggle();
                        }
                    } else {
                        m.bindPressed = false;
                    }
                }
            }

            Module fullbright = ModuleManager.getByName("FullBright");
            Module jumphack   = ModuleManager.getByName("JumpHack");
            Module fly   = ModuleManager.getByName("Fly");
            Module killaura = ModuleManager.getByName("KillAura");
            Module scaffold = ModuleManager.getByName("Scaffold");
            Module elytrafly = ModuleManager.getByName("ElytraFly");
            Module autototem = ModuleManager.getByName("AutoTotem");
            Module fastuse = ModuleManager.getByName("FastUse");
            Module aimbow = ModuleManager.getByName("AimBow");
            Module autoeat = ModuleManager.getByName("AutoEat");
            Module freecam = ModuleManager.getByName("Freecam");
            Module blink = ModuleManager.getByName("Blink");
            Module icespeed = ModuleManager.getByName("IceSpeed");
            Module autofish = ModuleManager.getByName("AutoFish");

            // Blink
            if (blink != null && blink.isEnabled()) {
                if (blinkBody == null) {
                    blinkBody = new EntityOtherPlayerMP(mc.world, mc.player.getGameProfile());
                    blinkBody.copyLocationAndAnglesFrom(mc.player);
                    blinkBody.rotationYawHead = mc.player.rotationYawHead;
                    mc.world.addEntityToWorld(-114514, blinkBody);
                }
                blinkDisableTime = 0;
            } else {
                if (!blinkPackets.isEmpty()) {
                    boolean delayEnabled = true;
                    double delayTicks = 1.0;
                    if (blink != null) {
                        for (Setting s : blink.settings) {
                            if (s instanceof BooleanSetting && s.name.equals("UseDelay")) {
                                delayEnabled = ((BooleanSetting) s).value;
                            } else if (s instanceof SliderSetting && s.name.equals("Delay")) {
                                delayTicks = ((SliderSetting) s).value;
                            }
                        }
                    }
                    if (!delayEnabled) {
                        blinkSending = true;
                        while (!blinkPackets.isEmpty()) {
                            mc.player.connection.sendPacket(blinkPackets.poll());
                        }
                        blinkSending = false;
                        blinkDisableTime = 0;
                    } else {
                        if (blinkDisableTime == 0) {
                            blinkDisableTime = System.currentTimeMillis();
                        }
                        if (System.currentTimeMillis() - blinkDisableTime >= (long)(delayTicks * 50.0)) {
                            blinkSending = true;
                            while (!blinkPackets.isEmpty()) {
                                mc.player.connection.sendPacket(blinkPackets.poll());
                            }
                            blinkSending = false;
                            blinkDisableTime = 0;
                        }
                    }
                } else {
                    blinkDisableTime = 0;
                }
                if (blinkBody != null) {
                    mc.world.removeEntityFromWorld(blinkBody.getEntityId());
                    blinkBody = null;
                }
            }

            // FastUse
            if (fastuse != null && fastuse.isEnabled()) {
                if (mc.gameSettings.keyBindUseItem.isKeyDown()) {
                    Vec3d eyePos = mc.player.getPositionEyes(1.0F);
                    Vec3d lookVec = mc.player.getLook(1.0F);
                    Vec3d reachVec = eyePos.add(
                        lookVec.x * 5.0,
                        lookVec.y * 5.0,
                        lookVec.z * 5.0
                    );
                    RayTraceResult trace = mc.world.rayTraceBlocks(
                        eyePos, reachVec, false, false, true
                    );
                    if (trace != null && trace.typeOfHit == RayTraceResult.Type.BLOCK) {
                        mc.playerController.processRightClickBlock(
                            mc.player,
                            mc.world,
                            trace.getBlockPos(),
                            trace.sideHit,
                            trace.hitVec,
                            EnumHand.MAIN_HAND
                        );
                    }
                }
            }
            // FullBright
            if (fullbright != null && fullbright.isEnabled()) {
                if (normalGamma < 0.0F) {
                    normalGamma = mc.gameSettings.gammaSetting;
                }
                mc.gameSettings.gammaSetting = 150.0F;
            } else if (normalGamma >= 0.0F) {
                mc.gameSettings.gammaSetting = normalGamma;
                normalGamma = -1.0F;
            }
            // JumpHack
            if (jumphack != null && jumphack.isEnabled()) {
                double verticalSpeed = 0.5;
                for (Setting setting : jumphack.settings)
                    if (setting instanceof SliderSetting && setting.name.equals("Vertical Speed"))
                        verticalSpeed = ((SliderSetting) setting).value;
                if (mc.gameSettings.keyBindJump.isKeyDown())  mc.player.motionY = verticalSpeed;
                if (mc.gameSettings.keyBindSneak.isKeyDown()) mc.player.motionY = -verticalSpeed;
            }
            // Fly
            if (fly != null && fly.isEnabled()) {
                float yaw = (float) Math.toRadians(mc.player.rotationYaw);
                double horizontalSpeed = 0.8;
                double verticalSpeed = 0.5;
                for (Setting s : fly.settings) {
                    if (s instanceof SliderSetting) {
                        if (s.name.equals("Horizontal Speed")) horizontalSpeed = ((SliderSetting) s).value;
                        else if (s.name.equals("Vertical Speed")) verticalSpeed = ((SliderSetting) s).value;
                    }
                }
                double mx = 0.0, mz = 0.0, my = 0.0;

                if (mc.gameSettings.keyBindJump.isKeyDown())  my =  verticalSpeed;
                if (mc.gameSettings.keyBindSneak.isKeyDown()) my = -verticalSpeed;

                if (mc.gameSettings.keyBindForward.isKeyDown()) {
                    mx -= Math.sin(yaw) * horizontalSpeed;
                    mz += Math.cos(yaw) * horizontalSpeed;
                }
                if (mc.gameSettings.keyBindBack.isKeyDown()) {
                    mx += Math.sin(yaw) * horizontalSpeed;
                    mz -= Math.cos(yaw) * horizontalSpeed;
                }
                // Стрейфыы
                if (mc.gameSettings.keyBindLeft.isKeyDown()) {
                    mx += Math.cos(yaw) * horizontalSpeed;
                    mz += Math.sin(yaw) * horizontalSpeed;
                }
                if (mc.gameSettings.keyBindRight.isKeyDown()) {
                    mx -= Math.cos(yaw) * horizontalSpeed;
                    mz -= Math.sin(yaw) * horizontalSpeed;
                }

                mc.player.motionX = mx;
                mc.player.motionY = my;
                mc.player.motionZ = mz;
            }

            // AimBow
            if (aimbow != null && aimbow.isEnabled()
                    && mc.player.getHeldItemMainhand().getItem() == Items.BOW) {
                EntityLivingBase target = null;
                double range = 16.0D;
                for (Setting s : aimbow.settings)
                    if (s instanceof SliderSetting && s.name.equals("Range"))
                        range = ((SliderSetting) s).value;
                double bestDistance = range * range;
                Vec3d eyePos = mc.player.getPositionEyes(1.0F);

                for (Entity entity : mc.world.loadedEntityList) {
                    if (!(entity instanceof EntityLivingBase)) continue;

                    EntityLivingBase living = (EntityLivingBase) entity;
                    if (living == mc.player || living.isDead || living.getHealth() <= 0.0F) continue;
                    if (isBot(living)) continue;

                    boolean targetPlayers = true;
                    boolean targetAnimals = true;
                    boolean targetMonsters = true;
                    boolean targetArmorStands = false;
                    for (Setting setting : aimbow.settings) {
                        if (setting instanceof BooleanSetting) {
                            BooleanSetting option = (BooleanSetting) setting;
                            if (option.name.equals("Players")) targetPlayers = option.value;
                            else if (option.name.equals("Animals")) targetAnimals = option.value;
                            else if (option.name.equals("Monsters")) targetMonsters = option.value;
                            else if (option.name.equals("ArmorStands")) targetArmorStands = option.value;
                        }
                    }
                    if (living instanceof EntityArmorStand && !targetArmorStands) continue;
                    if (living instanceof EntityPlayer && !targetPlayers) continue;
                    if (living instanceof EntityAnimal && !targetAnimals) continue;
                    if (living instanceof IMob && !targetMonsters) continue;
                    if (!(living instanceof EntityPlayer || living instanceof EntityAnimal
                            || living instanceof IMob || living instanceof EntityArmorStand)) continue;

                    double distance = mc.player.getDistanceSq(living);
                    if (distance >= bestDistance) continue;

                    Vec3d targetPos = new Vec3d(
                            living.posX,
                            living.posY + living.getEyeHeight() * 0.5D,
                            living.posZ
                    );
                    RayTraceResult blockTrace = mc.world.rayTraceBlocks(
                            eyePos, targetPos, false, true, false
                    );
                    if (blockTrace != null
                            && blockTrace.typeOfHit == RayTraceResult.Type.BLOCK) continue;

                    bestDistance = distance;
                    target = living;
                }

                if (target != null) {
                    double draw = 1.0D;
                    if (mc.player.isHandActive()
                            && mc.player.getActiveItemStack().getItem() == Items.BOW) {
                        draw = mc.player.getItemInUseCount() / 20.0D;
                        draw = (draw * draw + draw * 2.0D) / 3.0D;
                        draw = Math.min(draw, 1.0D);
                    }

                    double velocity = draw * 3.0D;
                    double gravity = 0.05D;
                    double startX = mc.player.posX;
                    double startY = mc.player.posY + mc.player.getEyeHeight();
                    double startZ = mc.player.posZ;
                    double motionX = target.posX - target.lastTickPosX;
                    double motionY = target.posY - target.lastTickPosY;
                    double motionZ = target.posZ - target.lastTickPosZ;
                    double targetX = target.posX;
                    double targetY = target.posY + target.getEyeHeight() * 0.5D;
                    double targetZ = target.posZ;
                    double pitchRadians = 0.0D;

                    for (int i = 0; i < 4; i++) {
                        double dx = targetX - startX;
                        double dz = targetZ - startZ;
                        double horizontal = Math.sqrt(dx * dx + dz * dz);
                        double dy = targetY - startY;
                        double v2 = velocity * velocity;
                        double discriminant = v2 * v2 - gravity
                                * (gravity * horizontal * horizontal + 2.0D * dy * v2);
                        if (discriminant < 0.0D || horizontal < 0.001D || velocity < 0.1D) break;

                        double tan = (v2 - Math.sqrt(discriminant)) / (gravity * horizontal);
                        pitchRadians = Math.atan(tan);
                        double cosPitch = Math.cos(pitchRadians);
                        if (cosPitch <= 0.001D) break;

                        double flightTime = horizontal / (velocity * cosPitch);
                        targetX = target.posX + motionX * flightTime;
                        targetY = target.posY + target.getEyeHeight() * 0.5D
                                + motionY * flightTime;
                        targetZ = target.posZ + motionZ * flightTime;
                    }

                    double dx = targetX - startX;
                    double dz = targetZ - startZ;
                    float yaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
                    float pitch = (float) (-pitchRadians * 180.0D / Math.PI);
                    
                    mc.player.rotationYaw = yaw;
                    mc.player.rotationPitch = pitch;
                }
            }

            // KillAura
            if (killaura != null && killaura.isEnabled()) {
                long now = System.currentTimeMillis();
                double delay = 100.0;
                for (Setting s : killaura.settings)
                    if (s instanceof SliderSetting && s.name.equals("Delay"))
                        delay = ((SliderSetting) s).value;
                if (now - lastAttackTime >= (long) delay) {
                    EntityLivingBase target = null;
                    double closestDist = 4.0;
                    boolean targetPlayers = true;
                    boolean targetAnimals = true;
                    boolean targetMonsters = true;
                    boolean targetArmorStands = false;
                    for (Setting setting : killaura.settings) {
                        if (setting instanceof SliderSetting && setting.name.equals("Range"))
                            closestDist = ((SliderSetting) setting).value;
                        else if (setting instanceof BooleanSetting) {
                            BooleanSetting option = (BooleanSetting) setting;
                            if (option.name.equals("Players")) targetPlayers = option.value;
                            else if (option.name.equals("Animals")) targetAnimals = option.value;
                            else if (option.name.equals("Monsters")) targetMonsters = option.value;
                            else if (option.name.equals("ArmorStands")) targetArmorStands = option.value;
                        }
                    }

                    AxisAlignedBB area = mc.player.getEntityBoundingBox().grow(closestDist);
                    List<EntityLivingBase> entities =
                            mc.world.getEntitiesWithinAABB(EntityLivingBase.class, area);

                    for (EntityLivingBase entity : entities) {
                        if (entity == mc.player || entity.isDead || entity.getHealth() <= 0) continue;
                        if (isBot(entity)) continue;
                        if (entity instanceof EntityArmorStand && !targetArmorStands) continue;
                        if (entity instanceof EntityPlayer && !targetPlayers) continue;
                        if (entity instanceof EntityAnimal && !targetAnimals) continue;
                        if (entity instanceof IMob && !targetMonsters) continue;
                        if (!(entity instanceof EntityPlayer || entity instanceof EntityAnimal
                                || entity instanceof IMob || entity instanceof EntityArmorStand)) continue;

                        double dist = mc.player.getDistance(entity);
                        if (dist < closestDist) {
                            closestDist = dist;
                            target = entity;
                        }
                    }

                    if (target != null && canSee(target)) {
                        double dx = target.posX - mc.player.posX;
                        double dz = target.posZ - mc.player.posZ;
                        double dy = (target.posY + target.getEyeHeight()) - (mc.player.posY + mc.player.getEyeHeight());
                        double dist = MathHelper.sqrt(dx * dx + dz * dz);

                        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                        float pitch = (float) (-(Math.atan2(dy, dist) * 180.0 / Math.PI));

                        mc.player.rotationYaw = yaw;
                        mc.player.rotationPitch = pitch;
                        mc.playerController.attackEntity(mc.player, target);
                        mc.player.swingArm(EnumHand.MAIN_HAND);

                        lastAttackTime = now;
                    }
                }
            }

            // AutoEat
            if (autoeat != null && autoeat.isEnabled()) {
                long now = System.currentTimeMillis();
                double threshold = 14.0;
                double delay = 300.0;
                double checkInterval = 100.0;
                String blacklist = "rotten_flesh,spider_eye,chorus_fruit";
                boolean eatWhileWalking = false;
                for (Setting s : autoeat.settings) {
                    if (s instanceof SliderSetting) {
                        if (s.name.equals("Threshold")) threshold = ((SliderSetting) s).value;
                        else if (s.name.equals("Delay")) delay = ((SliderSetting) s).value;
                        else if (s.name.equals("CheckInterval")) checkInterval = ((SliderSetting) s).value;
                    } else if (s instanceof TextFieldSetting && s.name.equals("Blacklist")) {
                        blacklist = ((TextFieldSetting) s).text;
                    } else if (s instanceof BooleanSetting && s.name.equals("EatWhileWalking")) {
                        eatWhileWalking = ((BooleanSetting) s).value;
                    }
                }

                if (autoEating) {
                    if (!mc.player.isHandActive()) {
                        setKeyPressed(mc.gameSettings.keyBindUseItem, false);
                        autoEating = false;
                    } else if (now >= autoEatStopTime) {
                        setKeyPressed(mc.gameSettings.keyBindUseItem, false);
                        autoEating = false;
                    }
                } else if (now - lastAutoEatCheck >= checkInterval) {
                    lastAutoEatCheck = now;
                    if (mc.player.getFoodStats().getFoodLevel() <= threshold
                            && !mc.player.isHandActive()
                            && getRightClickDelay() == 0) {
                        if (eatWhileWalking || !(mc.gameSettings.keyBindForward.isKeyDown()
                                || mc.gameSettings.keyBindBack.isKeyDown()
                                || mc.gameSettings.keyBindLeft.isKeyDown()
                                || mc.gameSettings.keyBindRight.isKeyDown())) {
                            int foodSlot = -1;
                            double bestSaturation = -1;
                            for (int i = 0; i < 9; i++) {
                                ItemStack stack = mc.player.inventory.getStackInSlot(i);
                                if (stack.isEmpty()) continue;
                                if (!(stack.getItem() instanceof ItemFood)) continue;
                                String name = stack.getItem().getRegistryName().getPath();
                                boolean banned = false;
                                for (String b : blacklist.split(",")) {
                                    if (name.contains(b.trim())) { banned = true; break; }
                                }
                                if (banned) continue;
                                ItemFood food = (ItemFood) stack.getItem();
                                double sat = food.getHealAmount(stack);
                                if (sat > bestSaturation) {
                                    bestSaturation = sat;
                                    foodSlot = i;
                                }
                            }
                            if (foodSlot != -1) {
                                mc.player.inventory.currentItem = foodSlot;
                                setKeyPressed(mc.gameSettings.keyBindUseItem, true);
                                callRightClickMouse();
                                autoEating = true;
                                autoEatStopTime = now + (long) delay;
                            }
                        }
                    }
                }
            }

            // Freecam
            if (freecam != null && freecam.isEnabled()) {
                if (!freecamWasActive) {
                    freecamWasActive = true;

                    freecamMotionX = mc.player.motionX;
                    freecamMotionY = mc.player.motionY;
                    freecamMotionZ = mc.player.motionZ;

                    freecamBody = new EntityOtherPlayerMP(mc.world, mc.player.getGameProfile());
                    freecamBody.copyLocationAndAnglesFrom(mc.player);
                    freecamBody.rotationYawHead = mc.player.rotationYawHead;
                    freecamBody.renderYawOffset = mc.player.renderYawOffset;
                    freecamBody.chasingPosX = freecamBody.posX;
                    freecamBody.chasingPosY = freecamBody.posY;
                    freecamBody.chasingPosZ = freecamBody.posZ;
                    mc.world.addEntityToWorld(-9999, freecamBody);
                    mc.setRenderViewEntity(freecamBody);

                    freecamPlayerBody = new EntityOtherPlayerMP(mc.world, mc.player.getGameProfile());
                    freecamPlayerBody.copyLocationAndAnglesFrom(mc.player);
                    freecamPlayerBody.rotationYawHead = mc.player.rotationYawHead;
                    freecamPlayerBody.renderYawOffset = mc.player.renderYawOffset;
                    freecamPlayerBody.chasingPosX = freecamPlayerBody.posX;
                    freecamPlayerBody.chasingPosY = freecamPlayerBody.posY;
                    freecamPlayerBody.chasingPosZ = freecamPlayerBody.posZ;
                    mc.world.addEntityToWorld(-9998, freecamPlayerBody);
                }

                // Fix: sync mouse rotation to freecam body
                freecamBody.rotationYaw = mc.player.rotationYaw;
                freecamBody.rotationPitch = mc.player.rotationPitch;
                freecamBody.prevRotationYaw = mc.player.prevRotationYaw;
                freecamBody.prevRotationPitch = mc.player.prevRotationPitch;
                freecamBody.rotationYawHead = mc.player.rotationYawHead;

                // Sync equipment only (no body rotation)
                if (freecamPlayerBody != null) {
                    for (int i = 0; i < 4; i++) {
                        freecamPlayerBody.inventory.armorInventory.set(
                            i, mc.player.inventory.armorInventory.get(i).copy()
                        );
                    }
                    freecamPlayerBody.inventory.currentItem = mc.player.inventory.currentItem;
                    freecamPlayerBody.inventory.mainInventory.set(
                        freecamPlayerBody.inventory.currentItem,
                        mc.player.inventory.getStackInSlot(mc.player.inventory.currentItem).copy()
                    );
                    freecamPlayerBody.inventory.offHandInventory.set(
                        0, mc.player.inventory.offHandInventory.get(0).copy()
                    );
                }

                boolean noclip = true;
                for (Setting s : freecam.settings)
                    if (s instanceof BooleanSetting && s.name.equals("NoClip"))
                        noclip = ((BooleanSetting) s).value;
                if (noclip) {
                    freecamBody.noClip = true;
                    freecamBody.onGround = false;
                    freecamBody.fallDistance = 0;
                }

                double speed = 0.8;
                double verticalSpeed = 0.5;
                for (Setting s : freecam.settings) {
                    if (s instanceof SliderSetting) {
                        if (s.name.equals("Speed")) speed = ((SliderSetting) s).value;
                        else if (s.name.equals("VerticalSpeed")) verticalSpeed = ((SliderSetting) s).value;
                    }
                }

                float yaw = (float) Math.toRadians(mc.player.rotationYaw);
                double mx = 0, my = 0, mz = 0;
                if (mc.gameSettings.keyBindJump.isKeyDown()) my = verticalSpeed;
                if (mc.gameSettings.keyBindSneak.isKeyDown()) my = -verticalSpeed;
                if (mc.gameSettings.keyBindForward.isKeyDown()) { mx -= Math.sin(yaw) * speed; mz += Math.cos(yaw) * speed; }
                if (mc.gameSettings.keyBindBack.isKeyDown()) { mx += Math.sin(yaw) * speed; mz -= Math.cos(yaw) * speed; }
                if (mc.gameSettings.keyBindLeft.isKeyDown()) { mx += Math.cos(yaw) * speed; mz += Math.sin(yaw) * speed; }
                if (mc.gameSettings.keyBindRight.isKeyDown()) { mx -= Math.cos(yaw) * speed; mz -= Math.sin(yaw) * speed; }

                freecamBody.motionX = mx;
                freecamBody.motionY = my;
                freecamBody.motionZ = mz;
                freecamBody.posX += mx;
                freecamBody.posY += my;
                freecamBody.posZ += mz;
                freecamBody.setPosition(freecamBody.posX, freecamBody.posY, freecamBody.posZ);
            } else if (freecamWasActive) {
                freecamWasActive = false;

                mc.setRenderViewEntity(mc.player);

                if (freecamBody != null) {
                    mc.world.removeEntityFromWorld(freecamBody.getEntityId());
                    freecamBody = null;
                }
                if (freecamPlayerBody != null) {
                    mc.world.removeEntityFromWorld(freecamPlayerBody.getEntityId());
                    freecamPlayerBody = null;
                }

                mc.player.motionX = freecamMotionX;
                mc.player.motionY = freecamMotionY;
                mc.player.motionZ = freecamMotionZ;

                mc.player.noClip = false;
                mc.player.fallDistance = 0;
            }

        // Scaffold
        // Fixed Scaffold`s Eagle
        if (scaffold != null && scaffold.isEnabled()) {
            BlockPos under = new BlockPos(
                MathHelper.floor(mc.player.posX),
                MathHelper.floor(mc.player.posY) - 1,
                MathHelper.floor(mc.player.posZ)
            );
            boolean needSneak = mc.world.isAirBlock(under) && mc.player.onGround;

            if (needSneak && !scaffoldSneaking) {
                setKeyPressed(mc.gameSettings.keyBindSneak, true);
                scaffoldSneaking = true;
            } else if (!needSneak && scaffoldSneaking) {
                setKeyPressed(mc.gameSettings.keyBindSneak, false);
                scaffoldSneaking = false;
            }

            long now = System.currentTimeMillis();
            if (now - lastScaffoldPlace >= 50) {
                int bx = MathHelper.floor(mc.player.posX);
                int by = MathHelper.floor(mc.player.posY) - 1;
                int bz = MathHelper.floor(mc.player.posZ);
                BlockPos below = new BlockPos(bx, by, bz);

                if (mc.world.isAirBlock(below) || mc.world.getBlockState(below).getBlock().isReplaceable(mc.world, below)) {
                    int blockSlot = findBlockSlot();
                        if (blockSlot != -1) {
                            int prevSlot = mc.player.inventory.currentItem;
                            float prevPitch = mc.player.rotationPitch;

                            if (blockSlot < 9) {
                                mc.player.inventory.currentItem = blockSlot;
                            } else {
                                mc.playerController.windowClick(0, blockSlot, prevSlot, ClickType.QUICK_MOVE, mc.player);
                            }

                            mc.player.rotationPitch = 90.0F;
                            Vec3d hitVec = new Vec3d(bx + 0.5, by + 1.0, bz + 0.5);
                            mc.playerController.processRightClickBlock(
                                mc.player,
                                mc.world,
                                below,
                                EnumFacing.UP,
                                hitVec,
                                EnumHand.MAIN_HAND
                            );

                            if (blockSlot < 9) {
                                mc.player.inventory.currentItem = prevSlot;
                            } else {
                                mc.playerController.windowClick(0, blockSlot, prevSlot, ClickType.QUICK_MOVE, mc.player);
                            }
                            mc.player.rotationPitch = prevPitch;
                            lastScaffoldPlace = now;
                        }
                }
            }
        }
        // ElytraFly
        if (elytrafly != null && elytrafly.isEnabled()) {
            ItemStack chest = mc.player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
            if (chest.getItem() instanceof ItemElytra && ItemElytra.isUsable(chest)) {
                if (!mc.player.isElytraFlying() && !mc.player.onGround && mc.player.motionY < 0.0) {
                    mc.player.connection.sendPacket(
                        new CPacketEntityAction(mc.player, CPacketEntityAction.Action.START_FALL_FLYING)
                    );
                }

                if (mc.player.isElytraFlying()) {
                    float yaw = (float) Math.toRadians(mc.player.rotationYaw);
                    double speed = 1.2;
                    double verticalSpeed = 0.6;
                    for (Setting setting : elytrafly.settings) {
                        if (setting instanceof SliderSetting && setting.name.equals("Speed"))
                            speed = ((SliderSetting) setting).value;
                        else if (setting instanceof SliderSetting && setting.name.equals("Vertical Speed"))
                            verticalSpeed = ((SliderSetting) setting).value;
                    }
                    double mx = 0.0;
                    double my = 0.0;
                    double mz = 0.0;

                    if (mc.gameSettings.keyBindJump.isKeyDown()) my = verticalSpeed;
                    if (mc.gameSettings.keyBindSneak.isKeyDown()) my = -verticalSpeed;

                    if (mc.gameSettings.keyBindForward.isKeyDown()) {
                        mx -= Math.sin(yaw) * speed;
                        mz += Math.cos(yaw) * speed;
                    }
                    if (mc.gameSettings.keyBindBack.isKeyDown()) {
                        mx += Math.sin(yaw) * speed;
                        mz -= Math.cos(yaw) * speed;
                    }
                    if (mc.gameSettings.keyBindLeft.isKeyDown()) {
                        mx += Math.cos(yaw) * speed;
                        mz += Math.sin(yaw) * speed;
                    }
                    if (mc.gameSettings.keyBindRight.isKeyDown()) {
                        mx -= Math.cos(yaw) * speed;
                        mz -= Math.sin(yaw) * speed;
                    }

                    mc.player.motionX = mx;
                    mc.player.motionY = my;
                    mc.player.motionZ = mz;
                }
            }
        }
        // AutoTotem
        if (autototem != null && autototem.isEnabled()) {
            if (mc.player.openContainer == mc.player.inventoryContainer) {
                ItemStack offhand = mc.player.getHeldItemOffhand();
                boolean hasTotem = !offhand.isEmpty() && offhand.getItem() == Items.TOTEM_OF_UNDYING;

                double delay = 150.0;
                for (Setting s : autototem.settings)
                    if (s instanceof SliderSetting && s.name.equals("Delay"))
                        delay = ((SliderSetting) s).value;

                if (hadTotem && !hasTotem) {
                    totemReactionTime = System.currentTimeMillis() + (long) delay;
                }
                hadTotem = hasTotem;

                if (System.currentTimeMillis() >= totemReactionTime) {
                    ItemStack cursor = mc.player.inventory.getItemStack();
                    if (!cursor.isEmpty() && cursor.getItem() == Items.TOTEM_OF_UNDYING) {
                        mc.playerController.windowClick(0, 45, 0, ClickType.PICKUP, mc.player);
                        mc.playerController.updateController();
                    } else if (!hasTotem && cursor.isEmpty()) {
                        int totemSlot = findTotemSlot();
                        if (totemSlot != -1) {
                            mc.playerController.windowClick(0, totemSlot, 0, ClickType.PICKUP, mc.player);
                            mc.playerController.windowClick(0, 45, 0, ClickType.PICKUP, mc.player);
                            if (!mc.player.inventory.getItemStack().isEmpty()) {
                                mc.playerController.windowClick(0, totemSlot, 0, ClickType.PICKUP, mc.player);
                            }
                            mc.playerController.updateController();
                        }
                    }
                }
            }
        }

        // IceSpeed
        if (icespeed != null && icespeed.isEnabled()) {
            if (mc.player != null && mc.world != null && mc.player.onGround) {
                BlockPos below = new BlockPos(
                    mc.player.posX,
                    mc.player.getEntityBoundingBox().minY - 0.01,
                    mc.player.posZ
                );
                Block block = mc.world.getBlockState(below).getBlock();
                if (block == Blocks.ICE || block == Blocks.PACKED_ICE || block == Blocks.FROSTED_ICE) {
                    double speed = 1.0;
                    for (Setting setting : icespeed.settings) {
                        if (setting instanceof SliderSetting && setting.name.equals("Speed")) {
                            speed = ((SliderSetting) setting).value;
                            break;
                        }
                    }
                    mc.player.motionX *= speed;
                    mc.player.motionZ *= speed;
                }
            }
        }

        // AutoFish
        if (autofish != null && autofish.isEnabled()) {
            boolean pauseOnGui = true;
            boolean bestRod = true;
            boolean smartCast = true;
            boolean randomizedAim = false;
            boolean autoCast = true;
            boolean autoRecast = true;
            boolean autoReel = true;
            double castDelay = 500.0D;
            double reelDelay = 150.0D;

            for (Setting setting : autofish.settings) {
                if (setting instanceof BooleanSetting) {
                    BooleanSetting option = (BooleanSetting) setting;
                    if ("Pause on GUI".equals(option.name)) pauseOnGui = option.value;
                    else if ("Best Rod".equals(option.name)) bestRod = option.value;
                    else if ("Smart Cast".equals(option.name)) smartCast = option.value;
                    else if ("Randomized Aim".equals(option.name)) randomizedAim = option.value;
                    else if ("Auto Cast".equals(option.name)) autoCast = option.value;
                    else if ("Auto Recast".equals(option.name)) autoRecast = option.value;
                    else if ("Auto Reel".equals(option.name)) autoReel = option.value;
                } else if (setting instanceof SliderSetting) {
                    SliderSetting slider = (SliderSetting) setting;
                    if ("Cast Delay".equals(slider.name)) castDelay = slider.value;
                    else if ("Reel Delay".equals(slider.name)) reelDelay = slider.value;
                }
            }

            if (!(pauseOnGui && mc.currentScreen != null)) {
                if (bestRod) {
                    int rodSlot = findBestFishingRodHotbar();
                    if (rodSlot >= 0) mc.player.inventory.currentItem = rodSlot;
                }

                ItemStack heldRod = mc.player.getHeldItemMainhand();
                if (!heldRod.isEmpty() && heldRod.getItem() instanceof ItemFishingRod) {
                    net.minecraft.entity.projectile.EntityFishHook hook = mc.player.fishEntity;
                    long now = System.currentTimeMillis();

                    if (hook == null) {
                        autoFishBiteDetected = false;
                        autoFishTrackedHookId = -1;
                        autoFishHookSeenAt = 0L;
                    } else if (hook.getEntityId() != autoFishTrackedHookId) {
                        autoFishTrackedHookId = hook.getEntityId();
                        autoFishHookSeenAt = now;
                        autoFishBiteDetected = false;
                    }

                    if (hook != null && autoReel && autoFishBiteDetected
                            && now - autoFishLastAction >= (long) reelDelay) {

                        autoFishBiteDetected = false;

                        mc.playerController.processRightClick(
                                mc.player, mc.world, EnumHand.MAIN_HAND);

                        autoFishLastAction = now;

                    } else if (hook == null
                            && ((!autoFishHasCast && autoCast)
                                || (autoFishHasCast && autoRecast))
                            && now - autoFishLastAction >= (long) castDelay) {

                        boolean aimReady = true;
                        if (smartCast) {
                            BlockPos target = findSmartFishingTarget();
                            if (target == null) {
                                aimReady = false;
                            } else {
                                Vec3d eyes = mc.player.getPositionEyes(1.0F);
                                Vec3d aim = new Vec3d(
                                        target.getX() + 0.5D,
                                        target.getY() + 0.88D,
                                        target.getZ() + 0.5D);

                                double dx = aim.x - eyes.x;
                                double dy = aim.y - eyes.y;
                                double dz = aim.z - eyes.z;
                                double horizontal = Math.sqrt(dx * dx + dz * dz);

                                float yaw = (float) (Math.atan2(dz, dx)
                                        * 180.0D / Math.PI) - 90.0F;
                                float pitch = (float) (-Math.atan2(dy, horizontal)
                                        * 180.0D / Math.PI);

                                if (randomizedAim) {
                                    yaw += (mc.player.getRNG().nextFloat() - 0.5F) * 2.0F;
                                    pitch += (mc.player.getRNG().nextFloat() - 0.5F) * 1.2F;
                                }

                                mc.player.rotationYaw = yaw;
                                mc.player.rotationPitch =
                                        MathHelper.clamp(pitch, -89.0F, 89.0F);
                            }
                        }

                        if (aimReady) {
                            mc.playerController.processRightClick(
                                    mc.player, mc.world, EnumHand.MAIN_HAND);
                            autoFishHasCast = true;
                            autoFishLastAction = now;
                        }
                    }
                }
            }
        } else {
            autoFishBiteDetected = false;
            autoFishTrackedHookId = -1;
            autoFishHookSeenAt = 0L;
            autoFishHasCast = false;
        }
    }

        // Added Trajectory and Freecam to ESP`s SubscribeEvent
        // ESP + Trajectory + Freecam body
        @SubscribeEvent
        public void onRenderWorldLast(RenderWorldLastEvent event) {
            Module esp = ModuleManager.getByName("ESP");
            Module trajectory = ModuleManager.getByName("Trajectory");
            if (mc.player == null || mc.world == null) return;

            float partialTicks = event.getPartialTicks();

            // Fix: use render view entity for offset so ESP aligns with freecam
            Entity viewEntity = mc.getRenderViewEntity();
            if (viewEntity == null) viewEntity = mc.player;

            double px = viewEntity.lastTickPosX + (viewEntity.posX - viewEntity.lastTickPosX) * partialTicks;
            double py = viewEntity.lastTickPosY + (viewEntity.posY - viewEntity.lastTickPosY) * partialTicks;
            double pz = viewEntity.lastTickPosZ + (viewEntity.posZ - viewEntity.lastTickPosZ) * partialTicks;

            // saving OpenGL status
            GlStateManager.pushMatrix();
            GlStateManager.disableTexture2D();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(2.0F);

            GL11.glPushMatrix();
            GL11.glTranslated(-px, -py, -pz);

            // ESP
            if (esp != null && esp.isEnabled()) {
                boolean showPlayers = true;
                boolean showAnimals = true;
                boolean showMonsters = true;
                boolean showArmorStands = false;
                boolean showItems = true;
                boolean showArrows = true;
                boolean showChests = true;
                for (Setting setting : esp.settings) {
                    if (setting instanceof BooleanSetting) {
                        BooleanSetting option = (BooleanSetting) setting;
                        if (option.name.equals("Players")) showPlayers = option.value;
                        else if (option.name.equals("Animals")) showAnimals = option.value;
                        else if (option.name.equals("Monsters")) showMonsters = option.value;
                        else if (option.name.equals("ArmorStands")) showArmorStands = option.value;
                        else if (option.name.equals("Items")) showItems = option.value;
                        else if (option.name.equals("Arrows")) showArrows = option.value;
                        else if (option.name.equals("Chests")) showChests = option.value;
                    }
                }

                GL11.glColor4f(0.6F, 0.0F, 1.0F, 1.0F);
                for (TileEntity te : mc.world.loadedTileEntityList) {
                    if (showChests && (te instanceof TileEntityChest || te instanceof TileEntityShulkerBox)) {
                        AxisAlignedBB box = new AxisAlignedBB(
                            te.getPos().getX(), te.getPos().getY(), te.getPos().getZ(),
                            te.getPos().getX() + 1, te.getPos().getY() + 1, te.getPos().getZ() + 1
                        );
                        drawEspBox(box);
                    }
                }

                GL11.glColor4f(1.0F, 0.0F, 0.0F, 1.0F);
                for (Entity entity : mc.world.loadedEntityList) {
                    if (entity instanceof EntityLivingBase && entity != mc.player) {
                        EntityLivingBase living = (EntityLivingBase) entity;
                        if (living.isDead || living.getHealth() <= 0) continue;
                        if (living instanceof EntityArmorStand && !showArmorStands) continue;
                        if (living instanceof EntityPlayer && !showPlayers) continue;
                        if (living instanceof EntityAnimal && !showAnimals) continue;
                        if (living instanceof IMob && !showMonsters) continue;
                        if (!(living instanceof EntityPlayer || living instanceof EntityAnimal
                                || living instanceof IMob || living instanceof EntityArmorStand)) continue;

                        double ex = living.lastTickPosX + (living.posX - living.lastTickPosX) * partialTicks;
                        double ey = living.lastTickPosY + (living.posY - living.lastTickPosY) * partialTicks;
                        double ez = living.lastTickPosZ + (living.posZ - living.lastTickPosZ) * partialTicks;

                        AxisAlignedBB box = living.getEntityBoundingBox()
                            .offset(ex - living.posX, ey - living.posY, ez - living.posZ)
                            .grow(0.1, 0.1, 0.1);
                        drawEspBox(box);
                    }
                }

                GL11.glColor4f(0.0F, 1.0F, 0.0F, 1.0F);
                for (Entity entity : mc.world.loadedEntityList) {
                    if ((entity instanceof EntityItem && showItems)
                            || (entity instanceof EntityArrow && showArrows)) {
                        double ex = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks;
                        double ey = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks;
                        double ez = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks;

                        AxisAlignedBB box = entity.getEntityBoundingBox()
                            .offset(ex - entity.posX, ey - entity.posY, ez - entity.posZ)
                            .grow(0.1, 0.1, 0.1);
                        drawEspBox(box);
                    }
                }
            }

            // Freecam
            if (TickHandler.freecamBody != null) {
                GL11.glColor4f(0.0F, 1.0F, 1.0F, 1.0F);
                double ex = TickHandler.freecamBody.lastTickPosX + (TickHandler.freecamBody.posX - TickHandler.freecamBody.lastTickPosX) * partialTicks;
                double ey = TickHandler.freecamBody.lastTickPosY + (TickHandler.freecamBody.posY - TickHandler.freecamBody.lastTickPosY) * partialTicks;
                double ez = TickHandler.freecamBody.lastTickPosZ + (TickHandler.freecamBody.posZ - TickHandler.freecamBody.lastTickPosZ) * partialTicks;
                AxisAlignedBB box = TickHandler.freecamBody.getEntityBoundingBox()
                        .offset(ex - TickHandler.freecamBody.posX, ey - TickHandler.freecamBody.posY, ez - TickHandler.freecamBody.posZ)
                        .grow(0.1, 0.1, 0.1);
                drawEspBox(box);
            }

            // Trajectory
            if (trajectory != null && trajectory.isEnabled()) {
                boolean showBow = true, showPearl = true, showSnowball = true, showEgg = true, showPotion = true, showFishing = true;
                double lineWidth = 2.0;
                double maxPoints = 200.0;
                for (Setting s : trajectory.settings) {
                    if (s instanceof BooleanSetting) {
                        if (s.name.equals("Bow")) showBow = ((BooleanSetting) s).value;
                        else if (s.name.equals("Pearl")) showPearl = ((BooleanSetting) s).value;
                        else if (s.name.equals("Snowball")) showSnowball = ((BooleanSetting) s).value;
                        else if (s.name.equals("Egg")) showEgg = ((BooleanSetting) s).value;
                        else if (s.name.equals("Potion")) showPotion = ((BooleanSetting) s).value;
                        else if (s.name.equals("Fishing")) showFishing = ((BooleanSetting) s).value;
                    } else if (s instanceof SliderSetting) {
                        if (s.name.equals("LineWidth")) lineWidth = ((SliderSetting) s).value;
                        else if (s.name.equals("MaxPoints")) maxPoints = ((SliderSetting) s).value;
                    }
                }

                ItemStack held = mc.player.getHeldItemMainhand();
                boolean shouldShow = false;
                float initialVelocity = 0f;
                float gravity = 0.03f;
                float drag = 0.99f;
                float hitSize = 0.5f;

                if (held.getItem() == Items.BOW && showBow && mc.player.isHandActive()) {
                    shouldShow = true;
                    float draw = (float) mc.player.getItemInUseCount() / 20.0f;
                    draw = (draw * draw + draw * 2.0f) / 3.0f;
                    initialVelocity = Math.min(draw, 1.0f) * 3.0f;
                    gravity = 0.05f;
                } else if (held.getItem() == Items.ENDER_PEARL && showPearl) {
                    shouldShow = true;
                    initialVelocity = 1.5f;
                    gravity = 0.03f;
                } else if (held.getItem() == Items.SNOWBALL && showSnowball) {
                    shouldShow = true;
                    initialVelocity = 1.5f;
                    gravity = 0.03f;
                } else if (held.getItem() == Items.EGG && showEgg) {
                    shouldShow = true;
                    initialVelocity = 1.5f;
                    gravity = 0.03f;
                } else if (held.getItem() == Items.SPLASH_POTION && showPotion) {
                    shouldShow = true;
                    initialVelocity = 0.5f;
                    gravity = 0.05f;
                } else if (held.getItem() instanceof ItemFishingRod && showFishing) {
                    shouldShow = true;
                    initialVelocity = 1.2f;
                    gravity = 0.04f;
                    drag = 0.92f;
                }

                if (shouldShow) {
                    double motionX = -Math.sin(Math.toRadians(mc.player.rotationYaw)) * Math.cos(Math.toRadians(mc.player.rotationPitch));
                    double motionY = -Math.sin(Math.toRadians(mc.player.rotationPitch));
                    double motionZ = Math.cos(Math.toRadians(mc.player.rotationYaw)) * Math.cos(Math.toRadians(mc.player.rotationPitch));

                    motionX *= initialVelocity;
                    motionY *= initialVelocity;
                    motionZ *= initialVelocity;

                    double startX = mc.player.lastTickPosX + (mc.player.posX - mc.player.lastTickPosX) * partialTicks;
                    double startY = mc.player.lastTickPosY + (mc.player.posY - mc.player.lastTickPosY) * partialTicks + mc.player.getEyeHeight() - 0.1;
                    double startZ = mc.player.lastTickPosZ + (mc.player.posZ - mc.player.lastTickPosZ) * partialTicks;

                    List<Vec3d> path = new ArrayList<>();
                    double tx = startX, ty = startY, tz = startZ;
                    double vx = motionX, vy = motionY, vz = motionZ;
                    boolean hitBlock = false;
                    boolean hitEntity = false;
                    Vec3d hitPos = null;

                    for (int tick = 0; tick < maxPoints; tick++) {
                        for (int sub = 0; sub < 5; sub++) {
                            path.add(new Vec3d(tx, ty, tz));
                            tx += vx / 5.0;
                            ty += vy / 5.0;
                            tz += vz / 5.0;
                        }

                        vx *= drag;
                        vy = vy * drag - gravity;
                        vz *= drag;

                        RayTraceResult blockHit = mc.world.rayTraceBlocks(
                                new Vec3d(tx - vx, ty - vy, tz - vz),
                                new Vec3d(tx, ty, tz),
                                false, true, false
                        );
                        if (blockHit != null && blockHit.typeOfHit == RayTraceResult.Type.BLOCK) {
                            hitBlock = true;
                            hitPos = new Vec3d(tx, ty, tz);
                            break;
                        }

                        AxisAlignedBB checkBox = new AxisAlignedBB(tx - hitSize, ty - hitSize, tz - hitSize,
                                tx + hitSize, ty + hitSize, tz + hitSize);
                        List<Entity> entities = mc.world.getEntitiesWithinAABBExcludingEntity(mc.player, checkBox);
                        for (Entity e : entities) {
                            if (e instanceof EntityLivingBase && !((EntityLivingBase) e).isDead) {
                                hitEntity = true;
                                hitPos = new Vec3d(tx, ty, tz);
                                break;
                            }
                        }
                        if (hitEntity) break;
                    }

                    if (hitPos == null) hitPos = new Vec3d(tx, ty, tz);

                    Tessellator tess = Tessellator.getInstance();
                    BufferBuilder buf = tess.getBuffer();

                    GlStateManager.disableDepth();
                    GlStateManager.depthMask(false);
                    GlStateManager.disableTexture2D();
                    GlStateManager.enableBlend();
                    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                    GL11.glLineWidth((float) lineWidth);

                    float r = hitEntity ? 1.0f : (hitBlock ? 0.0f : 1.0f);
                    float g = hitEntity ? 0.0f : (hitBlock ? 1.0f : 1.0f);
                    float b = 0.0f;

                    buf.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
                    for (Vec3d point : path) {
                        buf.pos(point.x, point.y, point.z).color(r, g, b, 0.75f).endVertex();
                    }
                    tess.draw();

                    double boxX = hitPos.x - 0.5;
                    double boxY = hitPos.y - 0.5;
                    double boxZ = hitPos.z - 0.5;

                    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
                    drawSolidBox(buf, boxX, boxY, boxZ, r, g, b, 0.25f);
                    tess.draw();

                    buf.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
                    drawOutlinedBox(buf, boxX, boxY, boxZ, r, g, b, 0.75f);
                    tess.draw();

                    GL11.glLineWidth(2.0F);
                    GlStateManager.disableBlend();
                    GlStateManager.enableTexture2D();
                    GlStateManager.depthMask(true);
                    GlStateManager.enableDepth();
                }
            }

            GL11.glPopMatrix();

            // Recovery OpenGL
            GlStateManager.disableBlend();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.popMatrix();
        }

        private void drawSolidBox(BufferBuilder buf, double x, double y, double z, float r, float g, float b, float a) {
            buf.pos(x, y, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x, y, z).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z).color(r, g, b, a).endVertex();
            buf.pos(x, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y, z).color(r, g, b, a).endVertex();
            buf.pos(x, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z + 1).color(r, g, b, a).endVertex();
        }

        private void drawOutlinedBox(BufferBuilder buf, double x, double y, double z, float r, float g, float b, float a) {
            buf.pos(x, y, z).color(r, g, b, a).endVertex(); buf.pos(x + 1, y, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z).color(r, g, b, a).endVertex(); buf.pos(x + 1, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z + 1).color(r, g, b, a).endVertex(); buf.pos(x, y, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y, z + 1).color(r, g, b, a).endVertex(); buf.pos(x, y, z).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z).color(r, g, b, a).endVertex(); buf.pos(x + 1, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z).color(r, g, b, a).endVertex(); buf.pos(x + 1, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y + 1, z + 1).color(r, g, b, a).endVertex(); buf.pos(x, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y + 1, z + 1).color(r, g, b, a).endVertex(); buf.pos(x, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x, y, z).color(r, g, b, a).endVertex(); buf.pos(x, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z).color(r, g, b, a).endVertex(); buf.pos(x + 1, y + 1, z).color(r, g, b, a).endVertex();
            buf.pos(x + 1, y, z + 1).color(r, g, b, a).endVertex(); buf.pos(x + 1, y + 1, z + 1).color(r, g, b, a).endVertex();
            buf.pos(x, y, z + 1).color(r, g, b, a).endVertex(); buf.pos(x, y + 1, z + 1).color(r, g, b, a).endVertex();
        }

        private void drawEspBox(AxisAlignedBB box) {
            GL11.glBegin(GL11.GL_LINES);

            GL11.glVertex3d(box.minX, box.minY, box.minZ); GL11.glVertex3d(box.maxX, box.minY, box.minZ);
            GL11.glVertex3d(box.maxX, box.minY, box.minZ); GL11.glVertex3d(box.maxX, box.minY, box.maxZ);
            GL11.glVertex3d(box.maxX, box.minY, box.maxZ); GL11.glVertex3d(box.minX, box.minY, box.maxZ);
            GL11.glVertex3d(box.minX, box.minY, box.maxZ); GL11.glVertex3d(box.minX, box.minY, box.minZ);

            GL11.glVertex3d(box.minX, box.maxY, box.minZ); GL11.glVertex3d(box.maxX, box.maxY, box.minZ);
            GL11.glVertex3d(box.maxX, box.maxY, box.minZ); GL11.glVertex3d(box.maxX, box.maxY, box.maxZ);
            GL11.glVertex3d(box.maxX, box.maxY, box.maxZ); GL11.glVertex3d(box.minX, box.maxY, box.maxZ);
            GL11.glVertex3d(box.minX, box.maxY, box.maxZ); GL11.glVertex3d(box.minX, box.maxY, box.minZ);

            GL11.glVertex3d(box.minX, box.minY, box.minZ); GL11.glVertex3d(box.minX, box.maxY, box.minZ);
            GL11.glVertex3d(box.maxX, box.minY, box.minZ); GL11.glVertex3d(box.maxX, box.maxY, box.minZ);
            GL11.glVertex3d(box.maxX, box.minY, box.maxZ); GL11.glVertex3d(box.maxX, box.maxY, box.maxZ);
            GL11.glVertex3d(box.minX, box.minY, box.maxZ); GL11.glVertex3d(box.minX, box.maxY, box.maxZ);
            GL11.glEnd();
        }

        // NoFall
        @SubscribeEvent
        public void onFall(LivingFallEvent event) {
            Module nofall = ModuleManager.getByName("NoFall");
            if (nofall != null && nofall.isEnabled()) {
                event.setCanceled(true);
            }
        }
    }

    // Added: HUD
    private static final HudFont HUD_FONT = new HudFont();

    private static final int[] HUD_COLORS = {
            0xFFFF3333, // Red
            0xFFFF9900, // Orange
            0xFFFFFF33, // Yellow
            0xFF33DD55, // Green
            0xFF33DDDD, // Cyan
            0xFF4488FF, // Blue
            0xFFAA55DD, // Purple
            0xFFFF66BB, // Pink
            0xFFFFFFFF  // White
    };

    @SubscribeEvent
    public void onRenderHud(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.TEXT) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) return;

        ModuleManager.init();
        Module hud = ModuleManager.getByName("HUD");
        if (hud == null || !hud.isEnabled()) return;

        float textScale = 0.75F;
        float lineSpacing = 1.0F;
        int selectedColor = 8;
        boolean rainbow = false;
        for (Setting setting : hud.settings) {
            if (setting instanceof SliderSetting && "Text Size".equals(setting.name)) {
                textScale = (float) ((SliderSetting) setting).value;
            } else if (setting instanceof SliderSetting && "Line Spacing".equals(setting.name)) {
                lineSpacing = (float) ((SliderSetting) setting).value;
            } else if (setting instanceof BooleanSetting) {
                BooleanSetting option = (BooleanSetting) setting;
                if ("Rainbow".equals(option.name) && option.value) {
                    rainbow = true;
                } else if (option.value) {
                    if ("Red".equals(option.name)) selectedColor = 0;
                    else if ("Orange".equals(option.name)) selectedColor = 1;
                    else if ("Yellow".equals(option.name)) selectedColor = 2;
                    else if ("Green".equals(option.name)) selectedColor = 3;
                    else if ("Cyan".equals(option.name)) selectedColor = 4;
                    else if ("Blue".equals(option.name)) selectedColor = 5;
                    else if ("Purple".equals(option.name)) selectedColor = 6;
                    else if ("Pink".equals(option.name)) selectedColor = 7;
                    else if ("White".equals(option.name)) selectedColor = 8;
                }
            }
        }

        List<Module> enabled = new ArrayList<>();
        for (Module module : ModuleManager.getAll()) {
            if (module != hud && module.isEnabled()) enabled.add(module);
        }
        if (enabled.isEmpty()) return;
        Collections.sort(enabled, (a, b) -> a.name.compareToIgnoreCase(b.name));

        HUD_FONT.ensureLoaded();
        if (!HUD_FONT.isLoaded()) return;

        ScaledResolution resolution = new ScaledResolution(mc);
        float scale = Math.max(0.50F, Math.min(1.25F, textScale));
        int maxWidth = 0;
        for (Module module : enabled) {
            maxWidth = Math.max(maxWidth, HUD_FONT.getStringWidth(module.name));
        }

        GlStateManager.pushMatrix();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.scale(scale, scale, 1.0F);

        int right = (int) ((resolution.getScaledWidth() - 6) / scale);
        int y = (int) (6 / scale);
        long now = System.currentTimeMillis();
        float hueBase = (now % 5000L) / 5000.0F;
        for (int i = 0; i < enabled.size(); i++) {
            Module module = enabled.get(i);
            int color = rainbow
                    ? (0xFF000000 | (java.awt.Color.HSBtoRGB(
                            (hueBase + i * 0.105F) % 1.0F, 1.0F, 1.0F) & 0x00FFFFFF))
                    : HUD_COLORS[selectedColor];
            int x = right - HUD_FONT.getStringWidth(module.name);
            HUD_FONT.drawString(module.name, x, y, color);
            y += Math.max(1, Math.round((HUD_FONT.fontHeight + 2) * lineSpacing));
        }

        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private static final class HudFont {
        private static final int ATLAS_SIZE = 512;
        private static final int CELL_SIZE = 32;
        private static final int CELLS_PER_ROW = 16;
        private static final int FONT_SIZE = 20;

        private DynamicTexture texture;
        private ResourceLocation textureLocation;
        private final int[] charWidths = new int[256];
        private int fontHeight = CELL_SIZE;
        private boolean attempted;

        void ensureLoaded() {
            if (attempted) return;
            attempted = true;

            try (java.io.InputStream input = ClickGui.class.getResourceAsStream(
                    "/assets/xainocheat/jupiteroid.ttf")) {
                if (input == null) {
                    System.err.println("[XainoCheat] Font not found: assets/xainocheat/jupiteroid.ttf");
                    return;
                }

                Font awtFont = Font.createFont(Font.TRUETYPE_FONT, input)
                        .deriveFont(Font.PLAIN, (float) FONT_SIZE);
                BufferedImage atlas = new BufferedImage(ATLAS_SIZE, ATLAS_SIZE, BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = atlas.createGraphics();
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                graphics.setFont(awtFont);
                graphics.setColor(java.awt.Color.WHITE);
                FontMetrics metrics = graphics.getFontMetrics();
                fontHeight = Math.min(CELL_SIZE, metrics.getHeight());

                for (int i = 0; i < 256; i++) {
                    char character = (char) i;
                    int cellX = (i % CELLS_PER_ROW) * CELL_SIZE;
                    int cellY = (i / CELLS_PER_ROW) * CELL_SIZE;
                    charWidths[i] = metrics.charWidth(character);
                    graphics.drawString(String.valueOf(character), cellX, cellY + metrics.getAscent());
                }
                graphics.dispose();

                texture = new DynamicTexture(atlas);
                textureLocation = Minecraft.getMinecraft().getTextureManager()
                        .getDynamicTextureLocation("xainocheat_jupiteroid_hud", texture);
            } catch (Exception exception) {
                System.err.println("[XainoCheat] Could not load Jupiteroid HUD font.");
                exception.printStackTrace();
                texture = null;
                textureLocation = null;
            }
        }

        boolean isLoaded() {
            return texture != null && textureLocation != null;
        }

        int getStringWidth(String value) {
            if (value == null) return 0;
            int width = 0;
            for (int i = 0; i < value.length(); i++) {
                int character = value.charAt(i);
                if (character < 0 || character >= charWidths.length) character = '?';
                width += charWidths[character];
            }
            return width;
        }

        void drawString(String value, int x, int y, int color) {
            if (!isLoaded() || value == null || value.isEmpty()) return;

            float red = ((color >> 16) & 255) / 255.0F;
            float green = ((color >> 8) & 255) / 255.0F;
            float blue = (color & 255) / 255.0F;
            float alpha = ((color >> 24) & 255) / 255.0F;

            Minecraft.getMinecraft().getTextureManager().bindTexture(textureLocation);
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.color(red, green, blue, alpha);
            GL11.glBegin(GL11.GL_QUADS);

            int drawX = x;
            for (int i = 0; i < value.length(); i++) {
                int character = value.charAt(i);
                if (character < 0 || character >= 256) character = '?';

                int cellX = (character % CELLS_PER_ROW) * CELL_SIZE;
                int cellY = (character / CELLS_PER_ROW) * CELL_SIZE;
                int charWidth = charWidths[character];
                if (charWidth <= 0) continue;

                float u0 = (float) cellX / ATLAS_SIZE;
                float v0 = (float) cellY / ATLAS_SIZE;
                float u1 = (float) (cellX + Math.max(1, charWidth)) / ATLAS_SIZE;
                float v1 = (float) (cellY + CELL_SIZE) / ATLAS_SIZE;
                int drawHeight = fontHeight;

                GL11.glTexCoord2f(u0, v0); GL11.glVertex2f(drawX, y);
                GL11.glTexCoord2f(u0, v1); GL11.glVertex2f(drawX, y + drawHeight);
                GL11.glTexCoord2f(u1, v1); GL11.glVertex2f(drawX + charWidth, y + drawHeight);
                GL11.glTexCoord2f(u1, v0); GL11.glVertex2f(drawX + charWidth, y);
                drawX += charWidth;
            }

            GL11.glEnd();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
