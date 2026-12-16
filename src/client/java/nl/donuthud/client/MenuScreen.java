package nl.donuthud.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

import nl.donuthud.DonutHudMod;
import nl.donuthud.client.game.GameManager;

/**
 * TheSpearMace's Donutmod menu.
 *
 * Every control is one of Minecraft's own Buttons (or the standard text box), so Minecraft itself handles all
 * clicking and typing. We only paint the black-and-gold look on top. Long pages are split into sub-pages with
 * Prev / Next buttons; sliders are "-" / "+" buttons.
 */
public final class MenuScreen extends Screen {
	private enum Page {
		DASHBOARD("Dashboard"), PROFIT("Profit HUD"), SKY("Sky"), TIKTOK("TikTok LIVE"), GAMES("Games"), PAY("Pay Confirm"),
		HUD("HUD & Layout"), ALERTS("Alerts"), THEME("Theme"), STATS("Statistics"), LAB("Feature Lab");

		final String label;

		Page(String label) {
			this.label = label;
		}
	}

	private static final Sprite[] ICONS = {Sprite.STAR, Sprite.COIN, Sprite.DONUT_SMALL, Sprite.HEART, Sprite.SWORD, Sprite.COIN_RED,
			Sprite.GIFT, Sprite.STAR, Sprite.DONUT_SMALL, Sprite.COIN, Sprite.GIFT};

	private static final double[] GOALS = {0, 100_000, 1_000_000, 10_000_000, 100_000_000, 1_000_000_000};
	private static final String[] GOAL_N = {"Off", "$100K", "$1M", "$10M", "$100M", "$1B"};
	private static final double[] MILES = {0, 100_000, 1_000_000, 10_000_000};
	private static final String[] MILE_N = {"Off", "$100K", "$1M", "$10M"};
	private static final double[] BIG = {100_000, 1_000_000, 10_000_000, 100_000_000};
	private static final String[] BIG_N = {"$100K", "$1M", "$10M", "$100M"};
	private static final double[] PAYMIN = {0, 10_000, 100_000, 1_000_000, 10_000_000};
	private static final String[] PAYMIN_N = {"Every payment", "$10K+", "$100K+", "$1M+", "$10M+"};
	private static final double[] FGOAL = {0, 10, 25, 50, 100, 250, 500, 1000};
	private static final String[] FGOAL_N = {"Off", "10", "25", "50", "100", "250", "500", "1000"};
	private static final int[] LOBBY = {15, 30, 60, 120};
	private static final String[] LOBBY_N = {"15 s", "30 s", "60 s", "120 s"};
	private static final int[] PORTS = {8765, 8766, 9000, 9001};
	private static final String[] PORT_N = {"8765", "8766", "9000", "9001"};
	private static final String[] JOIN_KW = {"!join", "!enter", "!play", "join"};
	private static final String[] WHEEL_KW = {"!spin", "!wheel", "spin"};
	private static final String[] RACE_KW = {"!race", "!ride", "race"};
	private static final String[] RAFFLE_KW = {"!raffle", "!ticket", "raffle"};
	private static final String[] HEADS_KW = {"!heads", "!h", "heads"};
	private static final String[] TAILS_KW = {"!tails", "!t", "tails"};

	private static Page page = Page.DASHBOARD;
	private static int sub = 0;
	private static long resetArmed = 0;

	// ------------------------------------------------------------------ row model

	private interface Builder {
		void build(MenuScreen s, int x, int y, int w);
	}

	/** One row of a page: its height and how to create its widgets. */
	private record R(int h, Builder b) {
	}

	/** A button that gets painted in our style. kind: 0 normal, 1 on, 2 off, 3 colour swatch, 4 selected tab, 5 tab. */
	private record Paint(Button button, int kind, int color) {
	}

	private record Txt(int x, int y, int w, Supplier<String> text, IntSupplier color) {
	}

	private final long openedAt = System.currentTimeMillis();
	private final List<Paint> paints = new ArrayList<>();
	private final List<Txt> texts = new ArrayList<>();
	private EditBox userBox;
	private int pageCount = 1;

	private int px;
	private int py;
	private int pw;
	private int ph;
	private int sbX;
	private int sbW;
	private int ctX;
	private int ctY;
	private int ctW;
	private int ctH;

	public MenuScreen() {
		super(Component.literal("TheSpearMace's Donutmod"));
	}

	// ------------------------------------------------------------------ building the screen

	@Override
	protected void init() {
		paints.clear();
		texts.clear();
		userBox = null;
		pw = Math.min(430, this.width - 8);
		ph = Math.min(262, this.height - 8);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		sbX = px + 6;
		sbW = 96;
		ctX = px + 108;
		ctY = py + 30;
		ctW = pw - 108 - 8;
		ctH = ph - 30 - 28;

		// sidebar
		Page[] pages = Page.values();
		int itemH = Math.max(14, Math.min(19, (ph - 30 - 14) / pages.length));
		for (int i = 0; i < pages.length; i++) {
			final Page target = pages[i];
			btn(sbX, py + 30 + i * itemH, sbW, itemH - 1, pages[i].label, () -> {
				page = target;
				sub = 0;
				this.rebuildWidgets();
			}, pages[i] == page ? 4 : 5, 0);
		}
		// close button
		btn(px + pw - 20, py + 5, 14, 14, "x", this::onClose, 0, 0);

		// content, split into sub-pages
		List<R> all = rows(page);
		List<List<R>> chunks = new ArrayList<>();
		List<R> cur = new ArrayList<>();
		int used = 0;
		for (R r : all) {
			if (used + r.h() > ctH && !cur.isEmpty()) {
				chunks.add(cur);
				cur = new ArrayList<>();
				used = 0;
			}
			cur.add(r);
			used += r.h();
		}
		if (!cur.isEmpty()) {
			chunks.add(cur);
		}
		pageCount = Math.max(1, chunks.size());
		sub = Math.max(0, Math.min(pageCount - 1, sub));
		int y = ctY;
		for (R r : chunks.isEmpty() ? List.<R>of() : chunks.get(sub)) {
			r.b().build(this, ctX, y, ctW);
			y += r.h();
		}

		// footer: previous / next sub-page
		int fy = py + ph - 24;
		if (pageCount > 1) {
			if (sub > 0) {
				btn(ctX, fy, 70, 18, "< Prev", () -> {
					sub = Math.max(0, sub - 1);
					this.rebuildWidgets();
				}, 0, 0);
			}
			if (sub < pageCount - 1) {
				btn(ctX + ctW - 70, fy, 70, 18, "Next >", () -> {
					sub = Math.min(pageCount - 1, sub + 1);
					this.rebuildWidgets();
				}, 0, 0);
			}
			final int total = pageCount;
			texts.add(new Txt(ctX + 70, fy + 5, ctW - 140, () -> "Page " + (sub + 1) + " / " + total, () -> Theme.GRAY));
		}
	}

	private Button btn(int x, int y, int w, int h, String text, Runnable action, int kind, int color) {
		Button b = Button.builder(Component.literal(text), bt -> action.run()).bounds(x, y, w, h).build();
		this.addRenderableWidget(b);
		paints.add(new Paint(b, kind, color));
		return b;
	}

	@Override
	public void onClose() {
		Config.save();
		super.onClose();
	}

	// ------------------------------------------------------------------ row factories

	private static R header(String text) {
		return new R(18, (s, x, y, w) -> s.texts.add(new Txt(x + 2, y + 7, w, () -> text, () -> Theme.accent())));
	}

	/** Dynamic one-line text (status etc.), re-read every frame. */
	private static R live(Supplier<String> text) {
		return live(text, () -> Theme.GRAY);
	}

	private static R live(Supplier<String> text, IntSupplier color) {
		return new R(12, (s, x, y, w) -> s.texts.add(new Txt(x + 4, y + 2, w - 8, text, color)));
	}

	/** Fixed text that is wrapped over several lines. */
	private static R note(String text) {
		List<String> lines = wrap(text, 50);
		return new R(lines.size() * 10 + 4, (s, x, y, w) -> {
			for (int i = 0; i < lines.size(); i++) {
				final String line = lines.get(i);
				s.texts.add(new Txt(x + 4, y + 1 + i * 10, w - 8, () -> line, () -> Theme.GRAY));
			}
		});
	}

	static List<String> wrap(String text, int cpl) {
		List<String> lines = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String word : text.split(" ")) {
			if (cur.length() > 0 && cur.length() + 1 + word.length() > cpl) {
				lines.add(cur.toString());
				cur.setLength(0);
			}
			if (cur.length() > 0) {
				cur.append(' ');
			}
			cur.append(word);
		}
		if (cur.length() > 0) {
			lines.add(cur.toString());
		}
		return lines;
	}

	private static R toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
		return new R(22, (s, x, y, w) -> {
			boolean on = get.getAsBoolean();
			s.btn(x, y, w, 20, label + ": " + (on ? "ON" : "OFF"), () -> {
				set.accept(!get.getAsBoolean());
				s.rebuildWidgets();
			}, on ? 1 : 2, 0);
		});
	}

	private static R cycle(String label, String[] options, IntSupplier get, IntConsumer set) {
		return new R(22, (s, x, y, w) -> {
			int i = Math.floorMod(get.getAsInt(), options.length);
			s.btn(x, y, 20, 20, "<", () -> {
				set.accept(Math.floorMod(get.getAsInt() - 1, options.length));
				s.rebuildWidgets();
			}, 0, 0);
			s.btn(x + 22, y, w - 44, 20, label + ": " + options[i], () -> {
				set.accept(Math.floorMod(get.getAsInt() + 1, options.length));
				s.rebuildWidgets();
			}, 0, 0);
			s.btn(x + w - 20, y, 20, 20, ">", () -> {
				set.accept(Math.floorMod(get.getAsInt() + 1, options.length));
				s.rebuildWidgets();
			}, 0, 0);
		});
	}

	private static R stepper(String label, double min, double max, double step, DoubleSupplier get, DoubleConsumer set, DoubleFunction<String> fmt) {
		return new R(22, (s, x, y, w) -> {
			s.btn(x, y, 20, 20, "-", () -> {
				set.accept(Math.max(min, Math.round((get.getAsDouble() - step) / step) * step));
				s.rebuildWidgets();
			}, 0, 0);
			s.btn(x + 22, y, w - 44, 20, label + ": " + fmt.apply(get.getAsDouble()), () -> {
				// the middle button is just a label
			}, 0, 0);
			s.btn(x + w - 20, y, 20, 20, "+", () -> {
				set.accept(Math.min(max, Math.round((get.getAsDouble() + step) / step) * step));
				s.rebuildWidgets();
			}, 0, 0);
		});
	}

	private static R action(String label, Runnable run) {
		return new R(22, (s, x, y, w) -> s.btn(x, y, w, 20, label, run, 0, 0));
	}

	/** Two buttons side by side. The actions may change the screen, so the page is rebuilt afterwards. */
	private static R two(String a, Runnable ra, String b, Runnable rb) {
		return new R(22, (s, x, y, w) -> {
			int bw = (w - 4) / 2;
			s.btn(x, y, bw, 20, a, () -> {
				ra.run();
				s.rebuildWidgets();
			}, 0, 0);
			s.btn(x + bw + 4, y, bw, 20, b, () -> {
				rb.run();
				s.rebuildWidgets();
			}, 0, 0);
		});
	}

	private static R swatches() {
		return new R(26, (s, x, y, w) -> {
			for (int i = 0; i < Theme.NAMES.length; i++) {
				final int idx = i;
				int color = i == Theme.NAMES.length - 1 ? Colors.argb(255, Config.I.customR, Config.I.customG, Config.I.customB) : Theme.accentRaw(i);
				s.btn(x + i * 30, y, 26, 22, "", () -> {
					Config.I.themeIndex = idx;
					s.rebuildWidgets();
				}, 3, color);
			}
		});
	}

	private static void toCustom() {
		Config c = Config.I;
		if (c.themeIndex != Theme.NAMES.length - 1) {
			int a = Theme.accent();
			c.customR = (a >> 16) & 255;
			c.customG = (a >> 8) & 255;
			c.customB = a & 255;
			c.themeIndex = Theme.NAMES.length - 1;
		}
	}

	/** Username box with the Connect and Disconnect buttons right next to it. */
	private static R usernameRow() {
		return new R(26, (s, x, y, w) -> {
			int bw = 72;
			int fw = w - 2 * bw - 8;
			EditBox box = new EditBox(s.font, x, y, fw, 20, Component.literal("TikTok username"));
			box.setMaxLength(24);
			box.setValue(Config.I.tiktokUser);
			box.setResponder(v -> Config.I.tiktokUser = v);
			s.addRenderableWidget(box);
			s.userBox = box;
			s.btn(x + fw + 4, y, bw, 20, "Connect", () -> TikTokManager.connect(box.getValue()), 0, 0);
			s.btn(x + fw + 8 + bw, y, bw, 20, "Disconnect", TikTokManager::disconnect, 0, 0);
		});
	}

	private static R feature(String name, String desc, boolean experimental, BooleanSupplier get, Consumer<Boolean> set, Runnable reset) {
		return new R(36, (s, x, y, w) -> {
			boolean on = get.getAsBoolean();
			s.btn(x, y, w - 56, 20, name + " [" + (experimental ? "EXPERIMENTAL" : "STABLE") + "]: " + (on ? "ON" : "OFF"), () -> {
				set.accept(!get.getAsBoolean());
				s.rebuildWidgets();
			}, on ? 1 : 2, 0);
			s.btn(x + w - 52, y, 52, 20, "Reset", () -> {
				reset.run();
				s.rebuildWidgets();
			}, 0, 0);
			s.texts.add(new Txt(x + 4, y + 23, w - 8, () -> desc, () -> Theme.GRAY));
		});
	}

	private static String onOff(boolean b) {
		return b ? "ON" : "OFF";
	}

	private static int idx(double[] arr, double v) {
		for (int i = 0; i < arr.length; i++) {
			if (arr[i] == v) {
				return i;
			}
		}
		return 0;
	}

	private static int idx(int[] arr, int v) {
		for (int i = 0; i < arr.length; i++) {
			if (arr[i] == v) {
				return i;
			}
		}
		return 0;
	}

	private static int idx(String[] arr, String v) {
		for (int i = 0; i < arr.length; i++) {
			if (arr[i].equalsIgnoreCase(v)) {
				return i;
			}
		}
		return 0;
	}

	private static void note(String title, String sub) {
		Alerts.pushCustom(title, sub, Theme.accent(), Sprite.STAR, false);
	}

	private static String pct(double v) {
		return (int) v + "%";
	}

	// ------------------------------------------------------------------ the pages

	private static List<R> rows(Page p) {
		Config c = Config.I;
		List<R> r = new ArrayList<>();
		switch (p) {
			case DASHBOARD:
				r.add(header("Overview"));
				r.add(live(() -> "Profit " + Money.signed(ProfitTracker.profit()) + "    lifetime " + Money.signed(Config.I.lifetimeProfit), () -> Theme.WHITE));
				r.add(live(() -> "TikTok: " + TikTokManager.message(), () -> TikTokManager.state() == TikTokManager.State.CONNECTED ? Theme.GREEN
						: TikTokManager.state() == TikTokManager.State.ERROR ? Theme.RED : Theme.GRAY));
				r.add(live(() -> "Game: " + GameManager.status()));
				r.add(live(() -> "Sky: " + SkyFx.NAMES[SkyFx.active(System.currentTimeMillis())] + (Config.I.skyPreset == 0 && !Config.I.skyCycle ? "" : "  (only above ground)")));
				r.add(header("Profiles"));
				for (int i = 1; i <= 3; i++) {
					final int n = i;
					r.add(two("Save profile " + n, () -> note("Profile " + n, Config.saveProfile(n) ? "saved" : "could not save"),
							"Load profile " + n, () -> note("Profile " + n, Config.loadProfile(n) ? "loaded" : "no saved profile")));
				}
				r.add(header("Safety"));
				r.add(two("Backup settings now", () -> note("Backup", Config.backup() ? "saved to config/donuthud-backups" : "failed"),
						"Reset ALL settings", () -> {
							long now = System.currentTimeMillis();
							if (now - resetArmed < 5000) {
								Config.resetAll();
								resetArmed = 0;
								note("Settings reset", "back to factory defaults");
							} else {
								resetArmed = now;
								note("Reset all settings?", "click again within 5 seconds");
							}
						}));
				break;
			case PROFIT:
				r.add(header("Profit tracking"));
				r.add(toggle("Profit HUD", () -> c.hudEnabled, v -> c.hudEnabled = v));
				r.add(cycle("Profit goal", GOAL_N, () -> idx(GOALS, c.goal), i -> c.goal = GOALS[i]));
				r.add(cycle("Milestone alert", MILE_N, () -> idx(MILES, c.milestone), i -> c.milestone = MILES[i]));
				r.add(live(() -> "Income +$" + Money.format(ProfitTracker.earned()) + "   Expenses -$" + Money.format(ProfitTracker.spent())
						+ "   Net " + Money.signed(ProfitTracker.profit()), () -> Theme.WHITE));
				r.add(two("Reset session", ProfitTracker::reset, "Simulate payment",
						() -> ProfitTracker.record(Kind.RECEIVED, 12_500 + Math.round(Math.random() * 90_000), "TestUser")));
				r.add(header("What counts as money"));
				r.add(toggle("Amount-only lines count as sales", () -> c.countSales, v -> c.countSales = v));
				r.add(toggle("Read sales from the action bar", () -> c.salesFromActionBar, v -> c.salesFromActionBar = v));
				r.add(header("Payment not counted?"));
				r.add(note("Test any chat line with:  /dhud line You paid Steve $5K   (it counts nothing, it only tells you if the line is recognised)."));
				r.add(live(() -> "Money messages your server sent (OK = counted, ?? = not):"));
				for (int i = 0; i < 6; i++) {
					final int n = i;
					r.add(live(() -> {
						List<ChatParser.Seen> seen = ChatParser.seen(6);
						int k = seen.size() - 6 + n;
						if (k < 0 || k >= seen.size()) {
							return n == 0 && seen.isEmpty() ? "(nothing yet - make a payment or a sale)" : "";
						}
						ChatParser.Seen s = seen.get(k);
						return (s.matched() ? "[OK] " : "[??] ") + s.text();
					}, () -> Theme.WHITE));
				}
				r.add(toggle("Save these lines to a file", () -> c.captureChat, v -> c.captureChat = v));
				break;
			case SKY:
				r.add(header("Custom sky (only above ground, overworld)"));
				r.add(cycle("Sky", SkyFx.NAMES, () -> c.skyPreset, i -> c.skyPreset = i));
				r.add(stepper("Intensity", 10, 100, 5, () -> c.skyIntensity, v -> c.skyIntensity = (int) v, MenuScreen::pct));
				r.add(toggle("Auto-cycle skies", () -> c.skyCycle, v -> c.skyCycle = v));
				r.add(stepper("Seconds per sky", 10, 120, 5, () -> c.skyCycleSeconds, v -> c.skyCycleSeconds = (int) v, v -> (int) v + " s"));
				r.add(two("Next sky", () -> c.skyPreset = 1 + (c.skyPreset % (SkyFx.NAMES.length - 1)), "Random sky",
						() -> c.skyPreset = 1 + (int) (Math.random() * (SkyFx.NAMES.length - 1))));
				r.add(header("Real sun and moon"));
				r.add(note("The 'DonutHUD Skies' resource pack gives a donut sun and neon moons. Switch it on or off under Options > Resource Packs. The sky layers fade out underground, in the Nether and in the End."));
				break;
			case TIKTOK:
				r.add(header("TikTok LIVE connection"));
				r.add(usernameRow());
				r.add(live(() -> "Status: " + TikTokManager.message(), () -> switch (TikTokManager.state()) {
					case CONNECTED -> Theme.GREEN;
					case ERROR -> Theme.RED;
					default -> Theme.WHITE;
				}));
				r.add(live(() -> "Viewers " + TikTokEvents.viewers + "  Followers " + TikTokEvents.followers + "  Likes " + TikTokEvents.likes + "  Gifts " + TikTokEvents.gifts));
				r.add(note("Needs Node.js from nodejs.org. The first Connect installs the TikTok library (about a minute). 'Connected' only appears when TikTok really answers."));
				r.add(toggle("Reconnect automatically", () -> c.autoReconnect, v -> c.autoReconnect = v));
				r.add(toggle("Connect when the game starts", () -> c.tiktokAutoConnect, v -> c.tiktokAutoConnect = v));
				r.add(header("Events"));
				r.add(toggle("Chat + status panel", () -> c.showFeed, v -> c.showFeed = v));
				r.add(toggle("Alerts for gifts, follows, shares", () -> c.tiktokAlerts, v -> c.tiktokAlerts = v));
				r.add(toggle("Heart / sword rain on gifts", () -> c.giftRain, v -> c.giftRain = v));
				r.add(cycle("Follower goal", FGOAL_N, () -> idx(FGOAL, c.followGoal), i -> c.followGoal = FGOAL[i]));
				r.add(header("Viewer commands in chat"));
				r.add(toggle("!sky !swords !donuts !hearts !confetti", () -> c.viewerCommands, v -> c.viewerCommands = v));
				r.add(stepper("Cooldown", 0, 120, 5, () -> c.viewerCooldown, v -> c.viewerCooldown = (int) v, v -> (int) v + " s"));
				r.add(header("Join words"));
				r.add(cycle("Giveaway / join", JOIN_KW, () -> idx(JOIN_KW, c.joinKeyword), i -> c.joinKeyword = JOIN_KW[i]));
				r.add(cycle("Wheel", WHEEL_KW, () -> idx(WHEEL_KW, c.wheelKeyword), i -> c.wheelKeyword = WHEEL_KW[i]));
				r.add(cycle("Horse race", RACE_KW, () -> idx(RACE_KW, c.raceKeyword), i -> c.raceKeyword = RACE_KW[i]));
				r.add(cycle("Raffle", RAFFLE_KW, () -> idx(RAFFLE_KW, c.raffleKeyword), i -> c.raffleKeyword = RAFFLE_KW[i]));
				r.add(cycle("Coinflip heads", HEADS_KW, () -> idx(HEADS_KW, c.headsKeyword), i -> c.headsKeyword = HEADS_KW[i]));
				r.add(cycle("Coinflip tails", TAILS_KW, () -> idx(TAILS_KW, c.tailsKeyword), i -> c.tailsKeyword = TAILS_KW[i]));
				r.add(note("Any word: /dhud keyword <join|wheel|race|raffle|heads|tails> <word>"));
				r.add(header("Connection"));
				r.add(toggle("Local receiver (this PC only)", () -> c.bridgeEnabled, v -> {
					c.bridgeEnabled = v;
					TikTokBridge.restart();
				}));
				r.add(cycle("Receiver port", PORT_N, () -> idx(PORTS, c.bridgePort), i -> {
					c.bridgePort = PORTS[i];
					TikTokBridge.restart();
				}));
				r.add(live(() -> "Receiver: " + TikTokBridge.status()));
				break;
			case GAMES:
				r.add(header("Open a lobby (viewers type the join word)"));
				r.add(two("Wheel of Fortune", () -> GameManager.openLobby(GameManager.Type.WHEEL), "Horse Race", () -> GameManager.openLobby(GameManager.Type.RACE)));
				r.add(two("Raffle", () -> GameManager.openLobby(GameManager.Type.RAFFLE), "Giveaway", () -> GameManager.openLobby(GameManager.Type.GIVEAWAY)));
				r.add(two("Coinflip vote", () -> GameManager.openLobby(GameManager.Type.COINFLIP), "Reaction game", () -> GameManager.openLobby(GameManager.Type.REACTION)));
				r.add(two("Chat poll", () -> GameManager.openLobby(GameManager.Type.POLL), "Stop game", GameManager::stop));
				r.add(two("Start / draw / flip", GameManager::start, "Add 5 test viewers", GameManager::fillTest));
				r.add(live(GameManager::status, () -> Theme.WHITE));
				r.add(header("Giveaway"));
				r.add(stepper("Number of winners", 1, 5, 1, () -> c.giveawayWinners, v -> c.giveawayWinners = (int) v, v -> String.valueOf((int) v)));
				r.add(note("Viewers join with the join word (no duplicates). Remove someone: /dhud giveaway remove <name>"));
				r.add(header("Behaviour"));
				r.add(toggle("Open a lobby on a game word", () -> c.autoOpenLobby, v -> c.autoOpenLobby = v));
				r.add(toggle("Start after the lobby time", () -> c.autoStart, v -> c.autoStart = v));
				r.add(cycle("Lobby time", LOBBY_N, () -> idx(LOBBY, c.lobbySeconds), i -> c.lobbySeconds = LOBBY[i]));
				r.add(toggle("Wheel slices are the viewers", () -> c.wheelUsesViewers, v -> c.wheelUsesViewers = v));
				r.add(note("Poll: /dhud poll Question | Option A | Option B | Option C"));
				break;
			case PAY:
				r.add(header("Pay Confirm (only your own /pay command)"));
				r.add(toggle("Ask before sending /pay", () -> c.payConfirm, v -> c.payConfirm = v));
				r.add(cycle("Ask from", PAYMIN_N, () -> idx(PAYMIN, c.payConfirmMin), i -> c.payConfirmMin = PAYMIN[i]));
				r.add(stepper("Duplicate block", 0, 30, 1, () -> c.payDoubleBlockSeconds, v -> c.payDoubleBlockSeconds = (int) v,
						v -> (int) v == 0 ? "off" : (int) v + " s"));
				r.add(toggle("Sound effects", () -> c.payConfirmSound, v -> c.payConfirmSound = v));
				r.add(note("Holds back YOUR /pay command. Press Y to confirm or N to cancel (or /dhud confirm, /dhud cancel). Nothing is bypassed: the server still decides. 'Server confirmed' only appears when the server's own 'You paid ...' message arrives."));
				r.add(two("Confirm now", PayConfirm::confirm, "Cancel", PayConfirm::cancel));
				r.add(header("Payment history"));
				for (int i = 0; i < 6; i++) {
					final int n = i;
					r.add(live(() -> {
						List<PayConfirm.Entry> h = PayConfirm.history(6);
						int k = h.size() - 6 + n;
						if (k < 0 || k >= h.size()) {
							return n == 0 && h.isEmpty() ? "(no payments yet)" : "";
						}
						PayConfirm.Entry e = h.get(k);
						return e.status + " - " + e.text;
					}, () -> Theme.WHITE));
				}
				break;
			case HUD:
				r.add(header("Panels"));
				r.add(toggle("Profit HUD", () -> c.hudEnabled, v -> c.hudEnabled = v));
				r.add(toggle("Profit graph", () -> c.showGraph, v -> c.showGraph = v));
				r.add(toggle("Top payers board", () -> c.showBoard, v -> c.showBoard = v));
				r.add(toggle("TikTok chat + status panel", () -> c.showFeed, v -> c.showFeed = v));
				r.add(toggle("Recent transactions", () -> c.showRecent, v -> c.showRecent = v));
				r.add(toggle("Profit per hour", () -> c.showRate, v -> c.showRate = v));
				r.add(toggle("Compact profit panel", () -> c.compactHud, v -> c.compactHud = v));
				r.add(stepper("Panel opacity", 20, 100, 5, () -> c.hudOpacity, v -> c.hudOpacity = (int) v, MenuScreen::pct));
				r.add(header("Positions (0% = left / top, 100% = right / bottom)"));
				r.add(stepper("Profit HUD  left-right", 0, 100, 5, () -> Math.round(c.profitX * 100), v -> c.profitX = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Profit HUD  up-down", 0, 100, 5, () -> Math.round(c.profitY * 100), v -> c.profitY = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Graph  left-right", 0, 100, 5, () -> Math.round(c.graphX * 100), v -> c.graphX = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Graph  up-down", 0, 100, 5, () -> Math.round(c.graphY * 100), v -> c.graphY = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Top payers  left-right", 0, 100, 5, () -> Math.round(c.boardX * 100), v -> c.boardX = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Top payers  up-down", 0, 100, 5, () -> Math.round(c.boardY * 100), v -> c.boardY = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("TikTok panel  left-right", 0, 100, 5, () -> Math.round(c.feedX * 100), v -> c.feedX = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("TikTok panel  up-down", 0, 100, 5, () -> Math.round(c.feedY * 100), v -> c.feedY = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Game panel  left-right", 0, 100, 5, () -> Math.round(c.gameX * 100), v -> c.gameX = (float) (v / 100), MenuScreen::pct));
				r.add(stepper("Game panel  up-down", 0, 100, 5, () -> Math.round(c.gameY * 100), v -> c.gameY = (float) (v / 100), MenuScreen::pct));
				r.add(action("Reset all positions", () -> {
					c.resetLayout();
					note("Layout", "panels back on default spots");
				}));
				break;
			case ALERTS:
				r.add(header("Alerts"));
				r.add(toggle("Payment alerts", () -> c.alertsEnabled, v -> c.alertsEnabled = v));
				r.add(toggle("Sound effects", () -> c.soundOn, v -> c.soundOn = v));
				r.add(stepper("Alert time", 2, 12, 1, () -> c.alertSeconds, v -> c.alertSeconds = (int) v, v -> (int) v + " s"));
				r.add(cycle("Sword rain from", BIG_N, () -> idx(BIG, c.bigPayment), i -> c.bigPayment = BIG[i]));
				r.add(header("Test"));
				r.add(two("Payment", () -> ProfitTracker.record(Kind.RECEIVED, 12_500, "TestUser"), "Big payment",
						() -> ProfitTracker.record(Kind.RECEIVED, Math.max(Config.I.bigPayment, 2_000_000), "BigSpender")));
				r.add(two("Sword rain", () -> Fx.swordRain(System.currentTimeMillis(), 4000), "Donut rain",
						() -> Fx.rain(Sprite.DONUT, 2, System.currentTimeMillis(), 4000)));
				r.add(two("Fireworks", () -> Fx.requestFireworks(4), "Confetti", Fx::requestConfetti));
				break;
			case THEME:
				r.add(header("Theme"));
				r.add(swatches());
				r.add(live(() -> "Selected: " + Theme.NAMES[Config.I.themeIndex], () -> Theme.WHITE));
				r.add(header("Custom colour (changes the 'Custom' theme)"));
				r.add(stepper("Red", 0, 255, 15, () -> Config.I.customR, v -> {
					toCustom();
					Config.I.customR = (int) v;
				}, v -> String.valueOf((int) v)));
				r.add(stepper("Green", 0, 255, 15, () -> Config.I.customG, v -> {
					toCustom();
					Config.I.customG = (int) v;
				}, v -> String.valueOf((int) v)));
				r.add(stepper("Blue", 0, 255, 15, () -> Config.I.customB, v -> {
					toCustom();
					Config.I.customB = (int) v;
				}, v -> String.valueOf((int) v)));
				r.add(toggle("Tint the vanilla menus too", () -> c.tintMenus, v -> c.tintMenus = v));
				break;
			case STATS:
				r.add(header("This session"));
				r.add(live(() -> "Playtime " + Money.duration(System.currentTimeMillis() - ProfitTracker.startMs) + "   Payments " + ProfitTracker.count, () -> Theme.WHITE));
				r.add(live(() -> "Best payment: " + (Stats.bestPayment > 0 ? "$" + Money.format(Stats.bestPayment) + " (" + Stats.bestWho + ")" : "none yet"), () -> Theme.WHITE));
				r.add(header("Top payers"));
				for (int i = 0; i < 5; i++) {
					final int n = i;
					r.add(live(() -> {
						List<Map.Entry<String, Double>> t = Stats.topPayers(5);
						return n < t.size() ? (n + 1) + ". " + t.get(n).getKey() + "  $" + Money.format(t.get(n).getValue()) : "";
					}, () -> Theme.WHITE));
				}
				r.add(header("Top TikTok gifters"));
				for (int i = 0; i < 3; i++) {
					final int n = i;
					r.add(live(() -> {
						List<Map.Entry<String, Integer>> t = Stats.topGifters(3);
						return n < t.size() ? (n + 1) + ". " + t.get(n).getKey() + "  " + t.get(n).getValue() + " gifts" : "";
					}, () -> Theme.WHITE));
				}
				r.add(header("Past sessions"));
				List<History.Session> sessions = History.load();
				for (int i = 0; i < Math.min(5, sessions.size()); i++) {
					History.Session s = sessions.get(sessions.size() - 1 - i);
					String line = s.date + "  " + Money.signed(s.profit) + "  (" + s.payments + " payments, " + Money.duration(s.durationMs) + ")";
					r.add(live(() -> line, () -> Theme.WHITE));
				}
				if (sessions.isEmpty()) {
					r.add(live(() -> "(saved when you reset a session or close the game)"));
				}
				r.add(header("Giveaway history"));
				List<History.Giveaway> gv = History.loadGiveaways();
				for (int i = 0; i < Math.min(4, gv.size()); i++) {
					History.Giveaway x = gv.get(gv.size() - 1 - i);
					String line = x.date + "  " + String.join(", ", x.winners) + "  (" + x.participants + " entered)";
					r.add(live(() -> line, () -> Theme.WHITE));
				}
				if (gv.isEmpty()) {
					r.add(live(() -> "(no giveaways yet)"));
				}
				break;
			default:
				r.add(header("Feature Lab"));
				r.add(note("Every switch here changes a real setting. Reset puts one feature back to its default."));
				r.add(feature("Sky auto-cycle", "Switches sky every few seconds with a fade.", true, () -> c.skyCycle, v -> c.skyCycle = v, () -> c.skyCycle = false));
				r.add(feature("Pay Confirm", "Holds back your own /pay until you confirm (Y/N).", true, () -> c.payConfirm, v -> c.payConfirm = v, () -> c.payConfirm = false));
				r.add(feature("TikTok on start", "Starts the TikTok bridge when the game launches.", true, () -> c.tiktokAutoConnect, v -> c.tiktokAutoConnect = v, () -> c.tiktokAutoConnect = false));
				r.add(feature("Viewer commands", "!sky !swords !donuts !hearts !confetti !fireworks.", false, () -> c.viewerCommands, v -> c.viewerCommands = v, () -> c.viewerCommands = true));
				r.add(feature("Gift rain", "Hearts and swords fall when someone sends a gift.", false, () -> c.giftRain, v -> c.giftRain = v, () -> c.giftRain = true));
				r.add(feature("Profit graph", "Small bar graph of your profit over time.", false, () -> c.showGraph, v -> c.showGraph = v, () -> c.showGraph = true));
				r.add(feature("Top payers board", "Who paid you the most this session.", false, () -> c.showBoard, v -> c.showBoard = v, () -> c.showBoard = false));
				r.add(feature("Money chat log", "Keeps money messages in config/donuthud-chatlog.txt.", false, () -> c.captureChat, v -> c.captureChat = v, () -> c.captureChat = true));
				r.add(feature("Menu tint", "Colours the vanilla menus with your accent.", false, () -> c.tintMenus, v -> c.tintMenus = v, () -> c.tintMenus = true));
				break;
		}
		return r;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean typing = userBox != null && userBox.isFocused();
		if (!typing && event.key() == KeyMappingHelper.getBoundKeyOf(DonutHudClient.menuKey).getValue()) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	// ------------------------------------------------------------------ drawing

	private static float ease(float t) {
		float u = 1f - Math.max(0f, Math.min(1f, t));
		return 1f - u * u * u;
	}

	private static String clip(net.minecraft.client.gui.Font f, String s, int maxW) {
		String out = s;
		while (f.width(out) > maxW && out.length() > 1) {
			out = out.substring(0, out.length() - 1);
		}
		return out;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		float e = ease((System.currentTimeMillis() - openedAt) / 300f);
		g.fillGradient(0, 0, this.width, this.height, Colors.alpha(0xFF000000, (int) (210 * e)), Colors.alpha(Theme.panel(), (int) (230 * e)));
		long now = System.currentTimeMillis();
		for (int i = 0; i < 46; i++) {
			int x = (int) ((i * 7919L + now / 45) % Math.max(1, this.width));
			int y = (int) (this.height - ((i * 104729L + now / 25) % Math.max(1, this.height)));
			g.fill(x, y, x + 1, y + 1, Colors.alpha(Theme.accent(), (int) (70 * e)));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		long now = System.currentTimeMillis();
		float t = (now - openedAt) / 520f;
		float wide = ease(t / 0.45f);
		float tall = ease((t - 0.25f) / 0.75f);
		int acc = Theme.accent();
		int cx = px + pw / 2;
		int cy = py + ph / 2;
		int halfW = (int) (pw / 2f * wide);
		int halfH = Math.max(1, (int) (ph / 2f * tall));

		g.enableScissor(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
		g.fill(px, py, px + pw, py + ph, Colors.fade(Theme.bg(), 0.97f));
		g.fill(px, py, px + pw, py + 3, acc);
		g.outline(px, py, pw, ph, Colors.fade(acc, 0.85f));
		g.fill(px, py + 24, px + pw, py + 25, Colors.alpha(acc, 90));
		g.fill(px + 103, py + 28, px + 104, py + ph - 8, Colors.alpha(acc, 60));
		float shine = (now % 3000) / 3000f;
		g.fill(px + (int) (shine * pw) - 20, py + 3, px + (int) (shine * pw) + 20, py + 4, Colors.alpha(0xFFFFFFFF, 90));

		Sprite.COIN.draw(g, px + 7, py + 8, 1, 1f);
		g.text(this.font, "TheSpearMace's Donutmod", px + 18, py + 8, acc, true);
		String ed = "Ultimate Edition 2.0   build " + DonutHudMod.BUILD;
		g.text(this.font, ed, px + pw - 26 - this.font.width(ed), py + 8, Theme.GRAY, false);

		// Minecraft draws its own buttons and text box here ...
		super.extractRenderState(g, mouseX, mouseY, delta);

		// ... and we paint our look over the buttons (the click still goes to Minecraft's button)
		for (Paint p : paints) {
			Button b = p.button();
			int bx = b.getX();
			int by = b.getY();
			int bw = b.getWidth();
			int bh = b.getHeight();
			boolean hover = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
			int fill;
			int border;
			switch (p.kind()) {
				case 1:
					fill = Colors.mix(Theme.panel(), acc, hover ? 0.7f : 0.55f);
					border = Theme.WHITE;
					break;
				case 2:
					fill = Colors.mix(0xFF141414, acc, hover ? 0.25f : 0.08f);
					border = Colors.fade(acc, 0.5f);
					break;
				case 3:
					fill = p.color();
					border = hover ? Theme.WHITE : 0xFF000000;
					break;
				case 4:
					fill = Colors.mix(Theme.panel(), acc, 0.7f);
					border = acc;
					break;
				case 5:
					fill = Colors.mix(Theme.panel(), acc, hover ? 0.4f : 0.1f);
					border = hover ? Theme.WHITE : Colors.fade(acc, 0.5f);
					break;
				default:
					fill = Colors.mix(Theme.panel(), acc, hover ? 0.5f : 0.16f);
					border = hover ? Theme.WHITE : Colors.fade(acc, 0.75f);
					break;
			}
			g.fill(bx, by, bx + bw, by + bh, Colors.alpha(fill, 255));
			g.outline(bx, by, bw, bh, border);
			if (p.kind() == 3 && Config.I.themeIndex == indexOfSwatch(bx)) {
				g.outline(bx - 1, by - 1, bw + 2, bh + 2, Theme.WHITE);
			}
			String label = b.getMessage().getString();
			if (!label.isEmpty()) {
				boolean tab = p.kind() == 4 || p.kind() == 5;
				String shown = clip(this.font, label, tab ? bw - 20 : bw - 6);
				int tx = tab ? bx + 16 : bx + (bw - this.font.width(shown)) / 2;
				g.text(this.font, shown, tx, by + (bh - 8) / 2, Theme.WHITE, true);
			}
		}
		// sidebar icons
		Page[] pages = Page.values();
		int itemH = Math.max(14, Math.min(19, (ph - 30 - 14) / pages.length));
		for (int i = 0; i < pages.length; i++) {
			// the label is centred by the paint above; the icon goes at the left edge of the button
			ICONS[i].draw(g, sbX + 4, py + 30 + i * itemH + Math.max(0, (itemH - 1 - ICONS[i].height()) / 2), 1, pages[i] == page ? 1f : 0.7f);
		}
		// text rows
		for (Txt tx : texts) {
			String s = tx.text().get();
			if (s != null && !s.isEmpty()) {
				g.text(this.font, clip(this.font, s, tx.w()), tx.x(), tx.y(), tx.color().getAsInt(), false);
			}
		}
		// placeholder for the empty username box
		if (userBox != null && userBox.getValue().isEmpty() && !userBox.isFocused()) {
			g.text(this.font, "TikTok username", userBox.getX() + 4, userBox.getY() + 6, 0xFF808080, false);
		}
		g.disableScissor();
	}

	/** Which theme swatch sits at this x position (swatches are 30 px apart starting at the content edge). */
	private int indexOfSwatch(int bx) {
		return (bx - ctX) / 30;
	}
}
