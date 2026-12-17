package org.codeberg.illusionclient.feature.ui;

import java.util.Locale;

public final class Casing {
	private Casing() {
	}

	public static String apply(String text, String mode, boolean removeSpaces) {
		String cased = switch (mode) {
			case "Headline" -> headline(text);
			case "Lowercase" -> text.toLowerCase(Locale.ROOT);
			case "Uppercase" -> text.toUpperCase(Locale.ROOT);
			default -> text;
		};
		return removeSpaces ? cased.replace(" ", "") : cased;
	}

	private static String headline(String text) {
		char[] chars = text.toCharArray();
		for (int i = 0; i < chars.length; i++) {
			if (i == 0 || chars[i - 1] == ' ' || chars[i - 1] == '-') chars[i] = Character.toUpperCase(chars[i]);
		}
		return new String(chars);
	}
}
