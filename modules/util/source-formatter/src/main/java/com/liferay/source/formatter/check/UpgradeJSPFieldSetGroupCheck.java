/**
 * SPDX-FileCopyrightText: (c) 2023 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.source.formatter.check;

import com.liferay.petra.string.StringBundler;
import com.liferay.portal.kernel.util.StringUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Tamyris Bernardo
 */
public class UpgradeJSPFieldSetGroupCheck
	extends BaseUpgradeMatcherReplacementCheck {

	@Override
	protected String formatMatcherIteration(
		String content, String newContent, Matcher matcher) {

		String indent = matcher.group(1);

		Matcher lineMatcher = _lineBreakPattern.matcher(matcher.group(2));

		return StringUtil.replaceFirst(
			newContent, matcher.group(),
			StringBundler.concat(
				indent, "<div class=\"sheet\">\n", indent,
				"\t<div class=\"panel-group panel-group-flush\">",
				lineMatcher.replaceAll("\n\t"), "</div>\n", indent, "</div>"));
	}

	@Override
	protected Pattern getPattern() {
		return _fieldSetGroupPattern;
	}

	@Override
	protected String[] getValidExtensions() {
		return new String[] {"jsp"};
	}

	private static final Pattern _fieldSetGroupPattern = Pattern.compile(
		"(\\t*)<liferay-frontend:fieldset-group(?:\\s[^>]*)?>(.*?)" +
			"</liferay-frontend:fieldset-group>",
		Pattern.DOTALL);
	private static final Pattern _lineBreakPattern = Pattern.compile(
		"\n(?!\n)");

}