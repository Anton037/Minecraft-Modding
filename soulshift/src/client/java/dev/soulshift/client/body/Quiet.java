package dev.soulshift.client.body;

/** While on, the client level swallows sounds and particles: hidden bodies are ticked for their animations only. */
public final class Quiet {
	private static boolean on;

	private Quiet() {
	}

	public static boolean isOn() {
		return on;
	}

	static void run(final Runnable action) {
		on = true;
		try {
			action.run();
		} finally {
			on = false;
		}
	}
}
