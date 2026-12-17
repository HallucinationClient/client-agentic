package org.codeberg.illusionclient.feature.module.api;

import org.codeberg.illusionclient.feature.config.api.Combo;

import java.lang.annotation.Annotation;
import java.util.List;
import java.util.stream.Collectors;

public final class Modes {
	@Combo(value = "Mode", source = "names")
	public String mode;

	final List<Mode<?>> list;
	private final String[] names;
	private final Description description;

	Modes(Mode<?>[] modes) {
		list = List.of(modes);
		names = list.stream().map(mode -> mode.name).toArray(String[]::new);
		mode = names[0];
		description = new Text(list.stream()
			.map(mode -> mode.description)
			.distinct()
			.collect(Collectors.joining(" ")));
	}

	public String[] names() {
		return names;
	}

	public Description description() {
		return description;
	}

	Mode<?> active() {
		for (Mode<?> candidate : list) {
			if (candidate.name.equals(mode)) return candidate;
		}
		return list.getFirst();
	}

	private record Text(String value) implements Description {
		@Override
		public Class<? extends Annotation> annotationType() {
			return Description.class;
		}
	}
}
