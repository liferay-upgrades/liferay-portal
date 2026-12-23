/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.upgrades.template.replacements.internal.upgrade.registry;

import com.liferay.portal.upgrade.registry.UpgradeStepRegistrator;
import com.liferay.upgrades.template.replacements.internal.upgrade.v1_0_1.FragmentEntryTemplateUpgradeProcess;

import org.osgi.service.component.annotations.Component;

/**
 * @author Aquiles Duarte
 */
@Component(service = UpgradeStepRegistrator.class)
public class TemplateReplacementsUpgradeStepRegistrator
	implements UpgradeStepRegistrator {

	@Override
	public void register(Registry registry) {
		registry.register(
			"0.0.0", "1.0.0",
			new com.liferay.upgrades.template.replacements.internal.upgrade.
				v1_0_0.DDMTemplateScriptUpgradeProcess());

		registry.register(
			"1.0.0", "1.0.1", new FragmentEntryTemplateUpgradeProcess());

		registry.register(
			"1.0.1", "1.0.2",
			new com.liferay.upgrades.template.replacements.internal.upgrade.
				v1_0_2.DDMTemplateScriptUpgradeProcess());
	}

}