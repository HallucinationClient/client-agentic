package org.codeberg.illusionclient.util;

import it.unimi.dsi.fastutil.floats.FloatArrayList;

public final class StatUtils {
	public static float mean(FloatArrayList values) {
		float sum = 0.0F;
		for (int i = 0; i < values.size(); i++) sum += values.getFloat(i);
		return sum / values.size();
	}

	public static float deviation(FloatArrayList values, float mean) {
		float sum = 0.0F;
		for (int i = 0; i < values.size(); i++) sum += (values.getFloat(i) - mean) * (values.getFloat(i) - mean);
		return (float) Math.sqrt(sum / values.size());
	}
}
