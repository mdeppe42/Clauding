package de.rccars.flitzer.core;

/** Handling characteristics and look of a car model. */
public final class CarSpec {
    public static final int STYLE_RACER = 0;
    public static final int STYLE_BUGGY = 1;
    public static final int STYLE_TRUCK = 2;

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

    public static final CarSpec[] ALL = {
            new CarSpec("Blitz", "Flach, schnell, rutschig", STYLE_RACER,
                    52, 27, 570, 500, 900, 9.2f, 3.3f, 1.0f, 0.0f),
            new CarSpec("Buggy", "Zieht stark, kann Gelände", STYLE_BUGGY,
                    50, 30, 545, 600, 900, 11.5f, 3.4f, 1.0f, 0.55f),
            new CarSpec("Brummi", "Schwer, viel Grip, schiebt", STYLE_TRUCK,
                    54, 34, 535, 560, 950, 13.5f, 3.2f, 1.7f, 0.35f),
    };

    /** Tuning levels (0..3) this spec was built with. */
    public int tires, motor, battery;

    /**
     * The same car with upgrades: tires add grip and a little steering, the motor top speed,
     * the battery acceleration and a longer turbo.
     */
    public CarSpec tuned(int tires, int motor, int battery) {
        if (tires == 0 && motor == 0 && battery == 0) return this;
        CarSpec s = new CarSpec(name, description, style, length, width, maxSpeed * (1f + 0.025f * motor),
                accel * (1f + 0.07f * battery), brake * (1f + 0.03f * tires), grip * (1f + 0.06f * tires),
                turn * (1f + 0.025f * tires), mass, offroad);
        s.tires = tires;
        s.motor = motor;
        s.battery = battery;
        return s;
    }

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
