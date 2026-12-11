/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.portlet.action;

import com.liferay.cms.migration.web.internal.constants.CMSMigrationPortletKeys;
import com.liferay.cms.migration.web.internal.migration.CMSMigrationReport;
import com.liferay.cms.migration.web.internal.migration.CMSMigrationReviewItemsAttachment;
import com.liferay.cms.migration.web.internal.util.CMSMigrationUtil;
import com.liferay.portal.kernel.backgroundtask.BackgroundTask;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskManager;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.portlet.JSONPortletResponseUtil;
import com.liferay.portal.kernel.portlet.bridges.mvc.BaseMVCResourceCommand;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCResourceCommand;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.portlet.ResourceRequest;
import jakarta.portlet.ResourceResponse;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Returns one page of the entries to review of a migration, so that the
 * migrations list never loads all of them.
 *
 * @author Gabriel Soares Alves Bernardo da Silva
 * @see    GetURLMappingsMVCResourceCommand
 */
@Component(
	property = {
		"jakarta.portlet.name=" + CMSMigrationPortletKeys.CMS_MIGRATION,
		"mvc.command.name=/cms_migration/get_review_items"
	},
	service = MVCResourceCommand.class
)
public class GetReviewItemsMVCResourceCommand extends BaseMVCResourceCommand {

	@Override
	protected void doServeResource(
			ResourceRequest resourceRequest, ResourceResponse resourceResponse)
		throws Exception {

		ThemeDisplay themeDisplay = (ThemeDisplay)resourceRequest.getAttribute(
			WebKeys.THEME_DISPLAY);

		BackgroundTask backgroundTask = CMSMigrationUtil.getBackgroundTask(
			_backgroundTaskManager,
			ParamUtil.getLong(resourceRequest, "backgroundTaskId"),
			themeDisplay);

		int page = Math.max(1, ParamUtil.getInteger(resourceRequest, "page"));
		int pageSize = Math.min(
			Math.max(1, ParamUtil.getInteger(resourceRequest, "pageSize", 20)),
			100);

		int start = (page - 1) * pageSize;

		CMSMigrationReport cmsMigrationReport = CMSMigrationReport.of(
			backgroundTask);

		JSONPortletResponseUtil.writeJSON(
			resourceRequest, resourceResponse,
			JSONUtil.put(
				"items",
				JSONUtil.toJSONArray(
					CMSMigrationReviewItemsAttachment.getReviewItemJSONObjects(
						backgroundTask, start, start + pageSize),
					reviewItemJSONObject -> JSONUtil.put(
						"changedDefaultLanguage",
						reviewItemJSONObject.getJSONObject(
							"changedDefaultLanguage")
					).put(
						"copiedTexts",
						reviewItemJSONObject.getJSONArray("copiedTexts")
					).put(
						"droppedTexts",
						reviewItemJSONObject.getJSONArray("droppedTexts")
					).put(
						"editURL",
						CMSMigrationUtil.getEditContentItemURL(
							reviewItemJSONObject.getLong("objectEntryId"),
							themeDisplay)
					).put(
						"skippedTexts",
						reviewItemJSONObject.getJSONArray("skippedTexts")
					).put(
						"title", reviewItemJSONObject.getString("title")
					))
			).put(
				"totalCount", cmsMigrationReport.getReviewItemsCount()
			));
	}

	@Reference
	private BackgroundTaskManager _backgroundTaskManager;

}