/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.portlet.action;

import com.liferay.cms.migration.web.internal.constants.CMSMigrationPortletKeys;
import com.liferay.cms.migration.web.internal.util.CMSMigrationUtil;
import com.liferay.portal.kernel.backgroundtask.BackgroundTask;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskManager;
import com.liferay.portal.kernel.backgroundtask.constants.BackgroundTaskConstants;
import com.liferay.portal.kernel.portlet.bridges.mvc.BaseMVCActionCommand;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCActionCommand;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.portlet.ActionRequest;
import jakarta.portlet.ActionResponse;

import java.io.Serializable;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Jessyca Ferreira
 */
@Component(
	property = {
		"jakarta.portlet.name=" + CMSMigrationPortletKeys.CMS_MIGRATION,
		"mvc.command.name=/cms_migration/cancel_cms_migration"
	},
	service = MVCActionCommand.class
)
public class CancelCMSMigrationMVCActionCommand extends BaseMVCActionCommand {

	@Override
	protected void doProcessAction(
			ActionRequest actionRequest, ActionResponse actionResponse)
		throws Exception {

		ThemeDisplay themeDisplay = (ThemeDisplay)actionRequest.getAttribute(
			WebKeys.THEME_DISPLAY);

		BackgroundTask backgroundTask = CMSMigrationUtil.getBackgroundTask(
			_backgroundTaskManager,
			ParamUtil.getLong(actionRequest, "backgroundTaskId"), themeDisplay);

		if (!CMSMigrationUtil.isCancellable(backgroundTask)) {
			return;
		}

		_backgroundTaskManager.amendBackgroundTask(
			backgroundTask.getBackgroundTaskId(),
			HashMapBuilder.<String, Serializable>putAll(
				backgroundTask.getTaskContextMap()
			).put(
				"cancelled", true
			).build(),
			BackgroundTaskConstants.STATUS_CANCELLED, new ServiceContext());
	}

	@Reference
	private BackgroundTaskManager _backgroundTaskManager;

}