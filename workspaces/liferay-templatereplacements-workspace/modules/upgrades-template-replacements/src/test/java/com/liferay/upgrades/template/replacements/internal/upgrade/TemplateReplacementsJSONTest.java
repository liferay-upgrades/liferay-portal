/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.upgrades.template.replacements.internal.upgrade;

import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.upgrades.template.replacements.internal.upgrade.util.TemplateReplacement;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/**
 * @author Albert Gomes Cabral
 */
public class TemplateReplacementsJSONTest {

	@Before
	public void setUp() throws Exception {
		_templateReplacementsPaths = _getTemplateReplacementsPaths();
	}

	@Test
	public void testIds() throws Exception {
		for (Path path : _templateReplacementsPaths) {
			JSONArray jsonArray = _getJSONArray(path);

			for (int i = 0; i < jsonArray.length(); i++) {
				JSONObject jsonObject = jsonArray.getJSONObject(i);

				String id = jsonObject.optString("id");

				Assert.assertTrue(id.startsWith("FTL-"));
			}
		}
	}

	@Test
	public void testTo() throws Exception {
		for (Path path : _templateReplacementsPaths) {
			JSONArray jsonArray = _getJSONArray(path);

			for (int i = 0; i < jsonArray.length(); i++) {
				JSONObject jsonObject = jsonArray.getJSONObject(i);

				String to = jsonObject.optString("to");

				if (to.contains(StringPool.DOLLAR)) {
					continue;
				}

				TemplateReplacement templateReplacement =
					new TemplateReplacement(
						jsonObject.optString("contextVariable"),
						jsonObject.optString("deprecatedClassName"),
						jsonObject.optString("from"),
						jsonObject.optBoolean("hasMessage"),
						jsonObject.optString("id"),
						_toStringArray(jsonObject.optJSONArray("methodNames")),
						_toStringArray(jsonObject.optJSONArray("newAssigns")),
						to);

				Pattern pattern = templateReplacement.getPattern();

				if (pattern == null) {
					continue;
				}

				Matcher matcher = pattern.matcher(to);

				Assert.assertFalse(
					StringBundler.concat(
						"Pattern ", jsonObject.optString("id"), " in ", path,
						" matches its own replacement"),
					matcher.find());
			}
		}
	}

	private static List<Path> _getTemplateReplacementsPaths() throws Exception {
		List<Path> paths = new ArrayList<>();

		try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(
				Paths.get(
					"src/main/resources/com/liferay/upgrades/template" +
						"/replacements/internal/upgrade"),
				"v*")) {

			for (Path path : directoryStream) {
				paths.add(
					path.resolve("dependencies/template-replacements.json"));
			}
		}

		return paths;
	}

	private JSONArray _getJSONArray(Path path) throws Exception {
		return new JSONArray(
			new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
	}

	private String[] _toStringArray(JSONArray jsonArray) {
		if (jsonArray == null) {
			return new String[0];
		}

		String[] values = new String[jsonArray.length()];

		for (int i = 0; i < jsonArray.length(); i++) {
			values[i] = jsonArray.getString(i);
		}

		return values;
	}

	private List<Path> _templateReplacementsPaths;

}