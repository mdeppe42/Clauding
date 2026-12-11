package de.rccars.flitzer.core;

/** Handling characteristics and look of a car model. */
public final class CarSpec {
    public static final int STYLE_RACER = 0;
    public static final int STYLE_BUGGY = 1;
    public static final int STYLE_TRUCK = 2;
    public static final int STYLE_STADIUM = 3;
    public static final int STYLE_BAJA = 4;

    public final String name;
    public final String description;
    public final int style;
    public final float length, width;
    public final float maxSpeed;   // world units / s
    public final float accel;      // units / s^2
    public final float brake;
    public final float grip;       // lateral velocity decay rate (1/s)
    public final float turn;       // max yaw rate (rad/s)
    public final float mass;
    /** How much of the off-road penalty this car ignores (0..1). */
    public final float offroad;

    public CarSpec(String name, String description, int style, float length, float width, float maxSpeed,
                   float accel, float brake, float grip, float turn, float mass, float offroad) {
        this.name = name;
        this.description = description;
        this.style = style;
        this.length = length;
        this.width = width;
        this.maxSpeed = maxSpeed;
        this.accel = accel;
        this.brake = brake;
        this.grip = grip;
        this.turn = turn;
        this.mass = mass;
        this.offroad = offroad;
    }

    /** The four models (own designs): monster truck, stadium truck, baja bug and buggy. */
    public static final CarSpec[] ALL = {
            new CarSpec("Monstertruck", "Riesenräder, schwer, schiebt alles weg", STYLE_TRUCK,
                    54, 34, 530, 560, 950, 13.5f, 3.1f, 1.8f, 0.6f),
            new CarSpec("Stadium Truck", "Ausgewogen, federt Sprünge weg", STYLE_STADIUM,
                    52, 31, 556, 545, 930, 11.8f, 3.3f, 1.25f, 0.45f),
            new CarSpec("Baja Bug", "Schnell, driftet gern", STYLE_BAJA,
                    50, 30, 575, 505, 900, 9.6f, 3.35f, 1.05f, 0.3f),
            new CarSpec("Buggy", "Zieht stark, kann Gelände", STYLE_BUGGY,
                    50, 30, 545, 600, 900, 11.5f, 3.4f, 1.0f, 0.55f),
    };

    /** Tuning levels (0..3) this spec was built with. */
    public int tires, motor, battery, charger;

    public CarSpec tuned(int tires, int motor, int battery) {
        return tuned(tires, motor, battery, 0);
    }

    /**
     * The same car with upgrades: tires add grip and a little steering, the motor top speed,
     * the battery acceleration and a longer turbo, the turbo charger a stronger turbo push.
     */
    public CarSpec tuned(int tires, int motor, int battery, int charger) {
        if (tires == 0 && motor == 0 && battery == 0 && charger == 0) return this;
        CarSpec s = new CarSpec(name, description, style, length, width, maxSpeed * (1f + 0.025f * motor),
                accel * (1f + 0.07f * battery), brake * (1f + 0.03f * tires), grip * (1f + 0.06f * tires),
                turn * (1f + 0.025f * tires), mass, offroad);
        s.tires = tires;
        s.motor = motor;
        s.battery = battery;
        s.charger = charger;
        return s;
    }

    /** Top speed factor while the built-in turbo burns. */
    public float turboBoost() {
        return boostAt(charger);
    }

    /** Acceleration factor while the built-in turbo burns. */
    public float turboPush() {
        return pushAt(charger);
    }

    static float boostAt(int charger) {
        return 1.3f + 0.07f * charger;
    }

    static float pushAt(int charger) {
        return 1.75f + 0.25f * charger;
    }

    /** The turbo power-up is as strong as the built-in turbo with the best turbo charger. */
    public static final float ITEM_BOOST = boostAt(Settings.UP_MAX), ITEM_PUSH = pushAt(Settings.UP_MAX);

    /** Seconds the turbo meter needs to fill up while driving. */
    public static final float TURBO_CHARGE = 11f;

    /** Seconds a turbo lasts with this car's battery. */
    public float turboTime() {
        return 2.1f * (1f + 0.1f * battery);
    }

    /** Normalized stats for the menu: speed, acceleration, grip. */
    public float statSpeed() {
        return (maxSpeed - 480) / 100f;
    }

    public float statAccel() {
        return (accel - 440) / 180f;
    }

    public float statGrip() {
        return (grip - 8f) / 6.5f;
    }

    public static final int[] COLORS = {
            0xFFE53935, // red
            0xFF1E88E5, // blue
            0xFFFDD835, // yellow
            0xFF43A047, // green
            0xFFFB8C00, // orange
            0xFF8E24AA, // purple
            0xFF00ACC1, // cyan
            0xFFEC407A, // pink
    };

    public static final String[] AI_NAMES = {
            "Turbo-Tina", "Kurven-Kalle", "Rasende Rosi", "Vollgas-Volker", "Drift-Doris", "Flitze-Fritz"
    };
}
