package ai.auth;

import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.gui.Button;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.gui.ZoomHud;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.world.MathClampUtils;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.util.math.MatrixStack;
import com.matrix.client.categories.bots.AutoElytraPilot;
import com.matrix.client.categories.bots.AutoTpaHere;
import com.matrix.client.categories.bots.CrystalPvpBot;
import com.matrix.client.utils.PlayerInputOverride;
import com.matrix.client.categories.bots.SwordPvpBot;
import com.matrix.client.categories.bots.TrapAlert;
import com.matrix.client.categories.combat.AimAssist;
import com.matrix.client.categories.combat.AnchorAura;
import com.matrix.client.categories.combat.AnchorMacro;
import com.matrix.client.categories.combat.AutoAggroPearl;
import com.matrix.client.categories.combat.AutoCart;
import com.matrix.client.categories.combat.AutoClicker;
import com.matrix.client.categories.combat.AutoHitCrystal;
import com.matrix.client.categories.combat.AutoHotbar;
import com.matrix.client.categories.combat.AutoInventoryTotem;
import com.matrix.client.categories.combat.AutoJumpReset;
import com.matrix.client.categories.combat.AutoShieldBreaker;
import com.matrix.client.categories.combat.AutoTotem;
import com.matrix.client.categories.combat.AutoTrap;
import com.matrix.client.categories.combat.TrapRadar;
import com.matrix.client.categories.combat.AutoXP;
import com.matrix.client.categories.combat.BedAura;
import com.matrix.client.categories.combat.CheatDetector;
import com.matrix.client.categories.combat.RotationHumanizer;
import com.matrix.client.categories.combat.Criticals;
import com.matrix.client.categories.combat.FightReady;
import com.matrix.client.categories.combat.Velocity;
import com.matrix.client.categories.combat.CrystalAura;
import com.matrix.client.categories.combat.CrystalOptimizer;
import com.matrix.client.categories.combat.HitBoxes;
import com.matrix.client.categories.combat.HitSelect;
import com.matrix.client.categories.combat.HitWindow;
import com.matrix.client.categories.combat.HitSwap;
import com.matrix.client.categories.combat.KeyPearl;
import com.matrix.client.categories.combat.MaceAura;
import com.matrix.client.categories.combat.MaceBomber;
import com.matrix.client.categories.combat.ObsidianOptimizer;
import com.matrix.client.categories.combat.PerfectWindCharge;
import com.matrix.client.categories.combat.Reach;
import com.matrix.client.categories.combat.SafeAnchor;
import com.matrix.client.categories.combat.SilentAim;
import com.matrix.client.categories.combat.TridentAssist;
import com.matrix.client.categories.combat.TriggerBot;
import com.matrix.client.categories.combat.WTap;
import com.matrix.client.categories.bots.AnchorHunter;
import com.matrix.client.categories.donutsmp.AntiVanish;
import com.matrix.client.categories.bots.AutoAreaMiner;
import com.matrix.client.categories.bots.AutoAuctionFlipper;
import com.matrix.client.categories.bots.AutoBuilder;
import com.matrix.client.categories.bots.AutoElytraFinder;
import com.matrix.client.categories.donutsmp.AutoMine;
import com.matrix.client.categories.donutsmp.AutoCraft;
import com.matrix.client.categories.donutsmp.AutoKit;
import com.matrix.client.categories.donutsmp.AutoOrder;
import com.matrix.client.categories.donutsmp.AutoRepair;
import com.matrix.client.categories.misc.AntiAFK;
import com.matrix.client.categories.misc.AutoAccept;
import com.matrix.client.categories.misc.Macro;
import com.matrix.client.categories.donutsmp.AutoSell;
import com.matrix.client.categories.donutsmp.AutoSellChest;
import com.matrix.client.categories.donutsmp.Bloodhound;
import com.matrix.client.categories.donutsmp.BoneDropper;
import com.matrix.client.categories.donutsmp.ActivityInspector;
import com.matrix.client.categories.donutsmp.ChunkFinder;
import com.matrix.client.categories.donutsmp.ChunkFinderV2;
import com.matrix.client.categories.donutsmp.DeepPlayerFinder;
import com.matrix.client.categories.donutsmp.FakePay;
import com.matrix.client.categories.donutsmp.FakeStats;
import com.matrix.client.categories.donutsmp.GamblingRigger;
import com.matrix.client.categories.donutsmp.NetheriteFinder;
import com.matrix.client.categories.donutsmp.RegionMap;
import com.matrix.client.categories.donutsmp.Relog;
import com.matrix.client.categories.bots.RtpBaseAlert;
import com.matrix.client.categories.donutsmp.SeedAnalyzer;
import com.matrix.client.categories.donutsmp.SusChunkESP;
import com.matrix.client.categories.donutsmp.SusChunkFinder;
import com.matrix.client.categories.donutsmp.SusChunkFinderV2;
import com.matrix.client.categories.donutsmp.SilentHome;
import com.matrix.client.categories.bots.SpawnerProtect;
import com.matrix.client.categories.donutsmp.SpecialItemBuyer;
import com.matrix.client.categories.donutsmp.StaffList;
import com.matrix.client.categories.bots.VillagerTradeBot;
import com.matrix.client.categories.donutsmp.WanderingTraderFinder;
import com.matrix.client.categories.misc.ACAlert;
import com.matrix.client.categories.misc.AutoPot;
import com.matrix.client.categories.misc.AutoPromo;
import com.matrix.client.categories.misc.AutoRespawn;
import com.matrix.client.categories.misc.AutoTool;
import com.matrix.client.categories.misc.BoatFly;
import com.matrix.client.categories.misc.Capes;
import com.matrix.client.utils.Cooldown;
import com.matrix.client.categories.misc.MatrixRadio;
import com.matrix.client.categories.misc.CreamyKeys;
import com.matrix.client.categories.misc.CustomCrosshair;
import com.matrix.client.categories.misc.CustomSkin;
import com.matrix.client.categories.misc.FOVSlider;
import com.matrix.client.categories.misc.FakeCoordinates;
import com.matrix.client.categories.misc.FakePlayer;
import com.matrix.client.categories.misc.FastPlace;
import com.matrix.client.categories.misc.DeathAutopsy;
import com.matrix.client.categories.misc.FarmReport;
import com.matrix.client.categories.misc.LagGraph;
import com.matrix.client.categories.misc.KitCompiler;
import com.matrix.client.categories.misc.InventoryHealer;
import com.matrix.client.categories.misc.PlayerMemory;
import com.matrix.client.categories.misc.Fastbreak;
import com.matrix.client.categories.misc.InventoryCleaner;
import com.matrix.client.categories.misc.NameProtect;
import com.matrix.client.categories.misc.ReactiveTheme;
import com.matrix.client.categories.misc.StreamMode;
import com.matrix.client.categories.misc.AntiTrap;
import com.matrix.client.categories.misc.OpSec;
import com.matrix.client.categories.misc.UpdateChecker;
import com.matrix.client.categories.misc.PotionRefill;
import com.matrix.client.categories.misc.SkinProtect;
import com.matrix.client.categories.misc.TimeChanger;
import com.matrix.client.categories.misc.WeatherChanger;
import com.matrix.client.categories.misc.WeatherNotifier;
import com.matrix.client.categories.misc.Zoom;
import com.matrix.client.categories.movement.AutoSpear;
import com.matrix.client.categories.movement.AutoWalk;
import com.matrix.client.categories.movement.Bridge;
import com.matrix.client.categories.movement.AutoMlg;
import com.matrix.client.categories.movement.Burrow;
import com.matrix.client.categories.movement.NoFall;
import com.matrix.client.categories.movement.NoSlow;
import com.matrix.client.categories.movement.Flight;
import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.categories.movement.KeepSprint;
import com.matrix.client.categories.movement.PearlCatchAssist;
import com.matrix.client.categories.movement.Scaffold;
import com.matrix.client.categories.movement.SpeedHack;
import com.matrix.client.categories.movement.SafeWalk;
import com.matrix.client.categories.movement.Sprint;
import com.matrix.client.categories.misc.AutoEat;
import com.matrix.client.utils.AutoVanish;
import com.matrix.client.categories.network.BackTrack;
import com.matrix.client.categories.network.Blink;
import com.matrix.client.utils.ConnectionTimeUtils;
import com.matrix.client.utils.EntityDamageUtils;
import com.matrix.client.categories.network.FakeLag;
import com.matrix.client.utils.InventoryPlayer;
import com.matrix.client.categories.network.KnockbackDelay;
import com.matrix.client.categories.misc.Optimizer;
import com.matrix.client.categories.settings.ClientSounds;
import com.matrix.client.categories.configs.Configs;
import com.matrix.client.categories.socials.Friends;
import com.matrix.client.categories.settings.GUISettings;
import com.matrix.client.categories.settings.License;
import com.matrix.client.categories.settings.MiddleClickFriend;
import com.matrix.client.categories.settings.Notifications;
import com.matrix.client.categories.settings.Panic;
import com.matrix.client.categories.settings.PinLock;
import com.matrix.client.categories.settings.SelfDestruct;
import com.matrix.client.categories.theme.ThemeCustomizer;
import com.matrix.client.categories.visuals.AtmosphericParticles;
import com.matrix.client.categories.visuals.BlockESP;
import com.matrix.client.categories.visuals.BlockHighlight;
import com.matrix.client.categories.visuals.BestOf;
import com.matrix.client.categories.visuals.CombatReplay;
import com.matrix.client.categories.visuals.BlockOverlay;
import com.matrix.client.categories.visuals.Cinematic;
import com.matrix.client.categories.visuals.CrystalField;
import com.matrix.client.categories.visuals.GhostReplay;
import com.matrix.client.categories.visuals.RoutePlanner;
import com.matrix.client.categories.visuals.KillEffects;
import com.matrix.client.categories.visuals.LoadoutScore;
import com.matrix.client.categories.visuals.SlowTools;
import com.matrix.client.categories.visuals.CustomFlame;
import com.matrix.client.categories.visuals.CustomSky;
import com.matrix.client.categories.visuals.CustomWorld;
import com.matrix.client.categories.visuals.FireFly;
import com.matrix.client.categories.visuals.Freelook;
import com.matrix.client.categories.visuals.Fullbright;
import com.matrix.client.categories.visuals.HandCustomer;
import com.matrix.client.categories.visuals.HeatColor;
import com.matrix.client.categories.visuals.HoleESP;
import com.matrix.client.categories.visuals.JumpCircles;
import com.matrix.client.categories.visuals.LootESP;
import com.matrix.client.categories.visuals.MobESP;
import com.matrix.client.categories.visuals.NameTags;
import com.matrix.client.categories.visuals.NoExplosions;
import com.matrix.client.categories.visuals.NoFarmLag;
import com.matrix.client.categories.visuals.NoFlame;
import com.matrix.client.categories.visuals.Particles;
import com.matrix.client.categories.visuals.PearlCatch;
import com.matrix.client.categories.visuals.PearlPrediction;
import com.matrix.client.categories.visuals.PlayerESP;
import com.matrix.client.categories.visuals.RealisticWater;
import com.matrix.client.categories.visuals.ShowHUD;
import com.matrix.client.categories.visuals.SkinChanger;
import com.matrix.client.categories.visuals.SpawnerFinder;
import com.matrix.client.categories.visuals.SlashTrail;
import com.matrix.client.categories.visuals.SpotifyHUD;
import com.matrix.client.categories.visuals.StorageESP;
import com.matrix.client.categories.visuals.SwordInspect;
import com.matrix.client.categories.visuals.TargetESP;
import com.matrix.client.categories.visuals.TotemCounter;
import com.matrix.client.categories.visuals.Trails;
import com.matrix.client.categories.visuals.Waypoints;
import com.matrix.client.categories.visuals.Xray;
import com.matrix.client.categories.visuals.DeathMarker;
import ai.auth.Module;
import com.matrix.client.utils.DeltaAngle;
import com.matrix.client.utils.DirExtractionUtils;
import com.matrix.client.utils.ExtUtils;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.InstanceTimeUtils;
import com.matrix.client.utils.PlayerScaffold;
import com.matrix.client.utils.ScaffoldTrade;
import com.matrix.client.utils.SwordBot;

public class ModuleRegistry {
    private static final Map<Class<? extends Module>, Module> modulesByClass;
    private static final List<Module> modules;
    // Resolved once at registration: the per-frame dispatch paths used to hash modulesByClass and
    // run instanceof for every one of these lookups on each frame.
    private static AutoBuilder autoBuilderCache;
    private static VillagerTradeBot villagerTradeBotCache;
    private static AutoAreaMiner autoAreaMinerCache;
    private static final Map<IconsPngType, List<Module>> modulesByCategory;
    /**
     * The enabled modules, in registration order, rebuilt from {@link Module#isEnabled()} when a
     * toggle marks the view dirty. Every dispatch loop used to walk all ~200 registered modules
     * and test isEnabled() on each; with this view the dispatch cost follows the modules that
     * are actually on. It is a derived view, not a second source of truth: a module that enables
     * or disables another one during a pass cannot shift a list under that pass.
     */
    private static Module[] enabledView;
    private static int enabledCount;
    private static boolean enabledDirty;

    static {
        modules = new ArrayList<>();
        modulesByCategory = new EnumMap<>(IconsPngType.class);
        modulesByClass = new IdentityHashMap<>();
        enabledView = new Module[16];
        enabledDirty = true;
    }

    private static void registerModule(Module module) {
        modules.add(module);
        modulesByClass.putIfAbsent(module.getClass(), module);
        modulesByCategory.get(module.getPageType()).add(module);
        // A module constructor may already enable itself (ThemeCustomizer): the view is rebuilt
        // from isEnabled() at the next dispatch instead of being maintained on every toggle.
        enabledDirty = true;
        if (module instanceof AutoBuilder autoBuilder) {
            autoBuilderCache = autoBuilder;
        } else if (module instanceof VillagerTradeBot villagerTradeBot) {
            villagerTradeBotCache = villagerTradeBot;
        } else if (module instanceof AutoAreaMiner autoAreaMiner) {
            autoAreaMinerCache = autoAreaMiner;
        }
    }

    public static Module getModule(Class<? extends Module> clazz) {
        return modulesByClass.get(clazz);
    }

    public static List<Module> getModules() {
        return modules;
    }

    public static List<Module> getModulesByCategory(IconsPngType category) {
        return modulesByCategory.getOrDefault(category, new ArrayList<>());
    }

    /** A toggle only marks the view dirty; the next dispatch rebuilds it once. */
    static void onModuleStateChanged() {
        enabledDirty = true;
    }

    /**
     * Rebuilds the enabled view into a <b>new</b> array, so a pass that already holds the old
     * reference iterates stable data even if an event nests another dispatch inside it.
     */
    private static void ensureEnabledView() {
        if (!enabledDirty) {
            return;
        }
        enabledDirty = false;
        int size = modules.size();
        // A fresh array on every rebuild, never the previous one: a nested dispatch keeps
        // iterating the array its pass captured while this rebuild replaces the field.
        Module[] view = new Module[Math.max(16, size)];
        int count = 0;
        for (int i = 0; i < size; i++) {
            Module module = modules.get(i);
            if (module.isEnabled()) {
                view[count++] = module;
            }
        }
        enabledView = view;
        enabledCount = count;
    }

    /**
     * Cost of the slowest enabled module, in milliseconds. Cheap enough for the per-frame
     * watchdog; the formatted summary below it allocates and only runs when reporting.
     */
    public static double profileTopCost() {
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        double top = 0.0D;
        for (int i = 0; i < limit; i++) {
            double value = view[i].getProfileMax();
            if (value > top) {
                top = value;
            }
        }
        return top;
    }

    /**
     * The three costliest enabled modules since startup as "Name 1.2 ms". Without this the
     * Optimizer report could only say "render3D is slow", never which module is responsible.
     */
    public static String profileTopSummary() {
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        int first = -1;
        int second = -1;
        int third = -1;
        double firstValue = 0.0D;
        double secondValue = 0.0D;
        double thirdValue = 0.0D;
        for (int i = 0; i < limit; i++) {
            double value = view[i].getProfileMax();
            if (value < 0.05D) continue;
            if (value > firstValue) {
                third = second;
                thirdValue = secondValue;
                second = first;
                secondValue = firstValue;
                first = i;
                firstValue = value;
            } else if (value > secondValue) {
                third = second;
                thirdValue = secondValue;
                second = i;
                secondValue = value;
            } else if (value > thirdValue) {
                third = i;
                thirdValue = value;
            }
        }
        if (first < 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        appendProfile(builder, view, limit, first, firstValue);
        appendProfile(builder, view, limit, second, secondValue);
        appendProfile(builder, view, limit, third, thirdValue);
        return builder.toString();
    }

    private static void appendProfile(StringBuilder builder, Module[] view, int count, int index, double value) {
        if (index < 0 || index >= count) {
            return;
        }
        if (builder.length() > 0) {
            builder.append(", ");
        }
        builder.append(view[index].getName()).append(' ').append(String.format(Locale.ROOT, "%.1f", value)).append(" ms");
    }

    public static void registerAllModules() {
        IconsPngType[] categories = IconsPngType.values();
        for (int i = 0; i < categories.length; ++i) {
            modulesByCategory.put(categories[i], new ArrayList<>());
        }
        registerModule(new ACAlert());
        registerModule(new AimAssist());
        registerModule(new AnchorHunter());
        registerModule(new AnchorAura());
        registerModule(new AnchorMacro());
        registerModule(new TrapRadar());
        registerModule(new AntiVanish());
        registerModule(new AtmosphericParticles());
        registerModule(new AutoAggroPearl());
        registerModule(new AutoAreaMiner());
        registerModule(new AutoAuctionFlipper());
        registerModule(new AutoBuilder());
        registerModule(new AutoCart());
        registerModule(new AutoClicker());
        registerModule(new AutoElytraFinder());
        registerModule(new AutoElytraPilot());
        registerModule(new AutoHitCrystal());
        registerModule(new AutoHotbar());
        registerModule(new AutoInventoryTotem());
        registerModule(new AutoJumpReset());
        registerModule(new AutoMine());
        registerModule(new AutoPot());
        registerModule(new AutoPromo());
        registerModule(new AutoSell());
        registerModule(new AutoCraft());
        registerModule(new AutoRepair());
        registerModule(new AutoRespawn());
        registerModule(new AutoOrder());
        registerModule(new AutoKit());
        registerModule(new AutoSellChest());
        registerModule(new AutoShieldBreaker());
        registerModule(new AutoSpear());
        registerModule(new AutoTool());
        registerModule(new AutoTotem());
        registerModule(new AutoTpaHere());
        registerModule(new AutoTrap());
        registerModule(new AutoWalk());
        registerModule(new Bridge());
        registerModule(new AutoMlg());
        registerModule(new Burrow());
        registerModule(new NoFall());
        registerModule(new NoSlow());
        registerModule(new AutoXP());
        registerModule(new BackTrack());
        registerModule(new BestOf());
        registerModule(new CombatReplay());
        registerModule(new CrystalField());
        registerModule(new Blink());
        registerModule(new BlockESP());
        registerModule(new BlockHighlight());
        registerModule(new BlockOverlay());
        registerModule(new Bloodhound());
        registerModule(new BoatFly());
        registerModule(new BoneDropper());
        registerModule(new Capes());
        registerModule(new Cinematic());
        registerModule(new ChunkFinder());
        registerModule(new ChunkFinderV2());
        registerModule(new ClientSounds());
        registerModule(new Configs());
        registerModule(new MatrixRadio());
        registerModule(new CreamyKeys());
        registerModule(new Criticals());
        registerModule(new CrystalAura());
        registerModule(new CrystalOptimizer());
        registerModule(new CrystalPvpBot());
        registerModule(new CustomCrosshair());
        registerModule(new CustomFlame());
        registerModule(new CustomSkin());
        registerModule(new CustomSky());
        registerModule(new CustomWorld());
        registerModule(new DeepPlayerFinder());
        registerModule(new FakeCoordinates());
        registerModule(new FakeLag());
        registerModule(new FakePay());
        registerModule(new FakePlayer());
        registerModule(new FakeStats());
        registerModule(new FarmReport());
        registerModule(new DeathAutopsy());
        registerModule(new LagGraph());
        registerModule(new KitCompiler());
        registerModule(new InventoryHealer());
        registerModule(new PlayerMemory());
        registerModule(new Fastbreak());
        registerModule(new FastPlace());
        registerModule(new FightReady());
        registerModule(new BedAura());
        registerModule(new CheatDetector());
        registerModule(new RotationHumanizer());
        registerModule(new Velocity());
        registerModule(new FireFly());
        registerModule(new Flight());
        registerModule(new FOVSlider());
        registerModule(new Freecam());
        registerModule(new Freelook());
        registerModule(new Friends());
        registerModule(new Fullbright());
        registerModule(new GamblingRigger());
        registerModule(new GhostReplay());
        registerModule(new GUISettings());
        registerModule(new HandCustomer());
        registerModule(new HeatColor());
        registerModule(new HitBoxes());
        registerModule(new HitSelect());
        registerModule(new HitSwap());
        registerModule(new HitWindow());
        registerModule(new HoleESP());
        registerModule(new InventoryCleaner());
        registerModule(new JumpCircles());
        registerModule(new KeepSprint());
        registerModule(new KillEffects());
        registerModule(new KeyPearl());
        registerModule(new KnockbackDelay());
        registerModule(new License());
        registerModule(new LoadoutScore());
        registerModule(new LootESP());
        registerModule(new MaceAura());
        registerModule(new MaceBomber());
        registerModule(new MiddleClickFriend());
        registerModule(new MobESP());
        registerModule(new NameProtect());
        registerModule(new OpSec());
        registerModule(new AntiTrap());
        registerModule(new StreamMode());
        registerModule(new UpdateChecker());
        registerModule(new NameTags());
        registerModule(new NetheriteFinder());
        registerModule(new NoExplosions());
        registerModule(new NoFarmLag());
        registerModule(new NoFlame());
        registerModule(new Notifications());
        registerModule(new Macro());
        registerModule(new AutoAccept());
        registerModule(new AntiAFK());
        registerModule(new ObsidianOptimizer());
        registerModule(new Optimizer());
        registerModule(new Panic());
        registerModule(new Particles());
        registerModule(new PearlCatch());
        registerModule(new PearlCatchAssist());
        registerModule(new PearlPrediction());
        registerModule(new PerfectWindCharge());
        registerModule(new PlayerESP());
        registerModule(new PotionRefill());
        registerModule(new Reach());
        registerModule(new RoutePlanner());
        registerModule(new ReactiveTheme());
        registerModule(new RealisticWater());
        registerModule(new RegionMap());
        registerModule(new Relog());
        registerModule(new RtpBaseAlert());
        registerModule(new TrapAlert());
        registerModule(new SafeAnchor());
        registerModule(new Scaffold());
        registerModule(new SeedAnalyzer());
        registerModule(new SelfDestruct());
        registerModule(new ShowHUD());
        registerModule(new SilentAim());
        registerModule(new SilentHome());
        registerModule(new SlowTools());
        registerModule(new SkinProtect());
        registerModule(new SkinChanger());
        registerModule(new SpawnerFinder());
        registerModule(new Xray());
        registerModule(new SpawnerProtect());
        registerModule(new SpecialItemBuyer());
        registerModule(new SpeedHack());
        registerModule(new SpotifyHUD());
        registerModule(new Sprint());
        registerModule(new SafeWalk());
        registerModule(new AutoEat());
        registerModule(new StaffList());
        registerModule(new StorageESP());
        registerModule(new SusChunkFinder());
        registerModule(new SusChunkFinderV2());
        registerModule(new SusChunkESP());
        registerModule(new ActivityInspector());
        registerModule(new SwordInspect());
        registerModule(new SwordPvpBot());
        registerModule(new TargetESP());
        registerModule(new ThemeCustomizer());
        registerModule(new TimeChanger());
        registerModule(new TotemCounter());
        registerModule(new Trails());
        registerModule(new TridentAssist());
        registerModule(new TriggerBot());
        registerModule(new VillagerTradeBot());
        registerModule(new WanderingTraderFinder());
        registerModule(new SlashTrail());
        registerModule(new Waypoints());
        registerModule(new DeathMarker());
        registerModule(new WeatherChanger());
        registerModule(new WeatherNotifier());
        registerModule(new WTap());
        registerModule(new Zoom());
    }

    private static volatile boolean diagnosticSkip;

    /**
     * The FPS diagnosis measures the modules by skipping their dispatch, never by toggling them:
     * setEnabled would run every onEnable/onDisable (build session, HTTP loops, saved config).
     */
    public static void setDiagnosticSkip(boolean value) {
        diagnosticSkip = value;
    }

    public static void onGameTick() {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        long profilerStart = Optimizer.isProfiling() ? System.nanoTime() : 0L;
        ExtUtils.updateFlagAction();
        ClientThreadUtils.updateOptionsTime();
        PlayerInputOverride.updateFlagTick();
        EntityDamageUtils.updateTimeInstance();
        ConnectionTimeUtils.update();
        AutoBuilder autoBuilder = autoBuilderCache;
        if (autoBuilder != null) {
            autoBuilder.updateTeamLeaving();
        }
        if (!diagnosticSkip) {
            ensureEnabledView();
            Module[] view = enabledView;
            int limit = enabledCount;
            boolean profile = Optimizer.isDiagnostics();
            for (int i = 0; i < limit; i++) {
                Module module = view[i];
                if (!module.isEnabled()) continue;
                if (profile) {
                    long moduleStart = System.nanoTime();
                    module.onReset();
                    module.recordProfile(0, System.nanoTime() - moduleStart);
                } else {
                    module.onReset();
                }
            }
        }
        if (autoBuilder != null) {
            autoBuilder.updateRestockDestroyed();
            autoBuilder.updateCancelledWorld();
        }
        VillagerTradeBot villagerTradeBot = villagerTradeBotCache;
        if (villagerTradeBot != null) {
            villagerTradeBot.updateVillagerTrader();
        }
        InstanceTimeUtils.updateDequeArray();
        MathClampUtils.updateFlagClamp();
        if (profilerStart != 0L) {
            Optimizer.recordTick(System.nanoTime() - profilerStart);
        }
    }

    public static void dispatchPacketSend(InventoryPlayer packetSendEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onPacketSend(packetSendEvent);
        }
    }

    public static void dispatchPacketReceive(AutoVanish packetReceiveEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onPacketReceive(packetReceiveEvent);
        }
    }

    public static void dispatchRender3D(QueueCommand render3DEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        if (diagnosticSkip) {
            return;
        }
        long profilerStart = Optimizer.isProfiling() ? System.nanoTime() : 0L;
        VertexBuilderUtils.handleCameraMatrix((MatrixStack) render3DEvent.matrices);
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        boolean profile = Optimizer.isDiagnostics();
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (!module.isEnabled()) continue;
            if (profile) {
                long moduleStart = System.nanoTime();
                module.onRender3D(render3DEvent);
                module.recordProfile(1, System.nanoTime() - moduleStart);
            } else {
                module.onRender3D(render3DEvent);
            }
        }
        AutoBuilder autoBuilder = autoBuilderCache;
        if (autoBuilder != null) {
            autoBuilder.handleStateEnum(render3DEvent);
            autoBuilder.handleWriteCamera(render3DEvent);
        }
        AutoAreaMiner autoAreaMiner = autoAreaMinerCache;
        if (autoAreaMiner != null && !autoAreaMiner.isEnabled()) {
            autoAreaMiner.handleProgressTick(render3DEvent);
        }
        VillagerTradeBot villagerTradeBot = villagerTradeBotCache;
        if (villagerTradeBot != null) {
            villagerTradeBot.handlePickCamera(render3DEvent);
        }
        VertexBuilderUtils.updateDrawImmediate();
        if (profilerStart != 0L) {
            Optimizer.recordRender3D(System.nanoTime() - profilerStart);
        }
    }

    public static void dispatchRender2D(TickProgress render2DEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        if (diagnosticSkip) {
            return;
        }
        long profilerStart = Optimizer.isProfiling() ? System.nanoTime() : 0L;
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        boolean profile = Optimizer.isDiagnostics();
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (!module.isEnabled()) continue;
            if (profile) {
                long moduleStart = System.nanoTime();
                module.onRender2D(render2DEvent);
                module.recordProfile(2, System.nanoTime() - moduleStart);
            } else {
                module.onRender2D(render2DEvent);
            }
        }
        AutoBuilder autoBuilder = autoBuilderCache;
        if (autoBuilder != null) {
            autoBuilder.handleChestPlayer(render2DEvent);
            autoBuilder.handleBaseLeaving(render2DEvent);
        }
        VillagerTradeBot villagerTradeBot = villagerTradeBotCache;
        if (villagerTradeBot != null) {
            villagerTradeBot.handlePickRight(render2DEvent);
        }
        if (profilerStart != 0L) {
            Optimizer.recordRender2D(System.nanoTime() - profilerStart);
        }
    }

    public static void dispatchZoomHud(ZoomHud event) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onZoomHud(event);
        }
    }

    public static void dispatchPostItemUse(Cooldown postItemUseEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onPostItemUse(postItemUseEvent);
        }
    }

    public static void dispatchPreItemUse(ScaffoldTrade preItemUseEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onPreItemUse(preItemUseEvent);
        }
        VillagerTradeBot villagerTradeBot = villagerTradeBotCache;
        if (villagerTradeBot != null) {
            villagerTradeBot.handleVillagerTrader(preItemUseEvent);
        }
    }

    public static void dispatchButtonClick(Button event) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onButtonClick(event);
        }
        AutoBuilder autoBuilder = autoBuilderCache;
        if (autoBuilder != null) {
            autoBuilder.handleKeybindScreen(event);
        }
    }

    public static void dispatchSwordBot(SwordBot event) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onSwordBot(event);
        }
        AutoBuilder autoBuilder = autoBuilderCache;
        if (autoBuilder != null) {
            autoBuilder.handleKeybindScreen(event);
        }
        VillagerTradeBot villagerTradeBot = villagerTradeBotCache;
        if (villagerTradeBot != null) {
            villagerTradeBot.handleKeybindScreen(event);
        }
    }

    public static void dispatchCameraAngle(DeltaAngle cameraEvent) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onCameraAngle(cameraEvent);
        }
    }

    public static void dispatchPlayerScaffold(PlayerScaffold event) {
        if (DirExtractionUtils.isFlag()) {
            return;
        }
        ensureEnabledView();
        Module[] view = enabledView;
        int limit = enabledCount;
        for (int i = 0; i < limit; i++) {
            Module module = view[i];
            if (module.isEnabled()) module.onPlayerScaffold(event);
        }
    }
}
