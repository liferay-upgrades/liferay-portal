/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.portlet.action.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.counter.kernel.service.CounterLocalService;
import com.liferay.portal.background.task.model.BackgroundTask;
import com.liferay.portal.background.task.service.BackgroundTaskLocalService;
import com.liferay.portal.kernel.backgroundtask.constants.BackgroundTaskConstants;
import com.liferay.portal.kernel.model.Company;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCActionCommand;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.security.permission.PermissionChecker;
import com.liferay.portal.kernel.security.permission.PermissionCheckerFactoryUtil;
import com.liferay.portal.kernel.security.permission.PermissionThreadLocal;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionRequest;
import com.liferay.portal.kernel.test.portlet.MockLiferayPortletActionResponse;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.test.util.UserTestUtil;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;

import jakarta.portlet.PortletException;

import java.util.Date;
import java.util.HashMap;

import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * @author Jessyca Ferreira
 */
@RunWith(Arquillian.class)
public class CancelCMSMigrationMVCActionCommandTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Before
	public void setUp() throws Exception {
		_company = _companyLocalService.getCompany(
			TestPropsValues.getCompanyId());
	}

	@Test
	public void testProcessAction() throws Exception {
		_inProgressBackgroundTask = _addBackgroundTask(
			false, BackgroundTaskConstants.STATUS_IN_PROGRESS,
			"com.liferay.cms.migration.web.internal.background.task." +
				"CMSMigrationBackgroundTaskExecutor");

		_user = UserTestUtil.addUser();

		try {
			_processAction(
				_inProgressBackgroundTask,
				PermissionCheckerFactoryUtil.create(_user));

			Assert.fail();
		}
		catch (PortletException portletException) {
			Assert.assertTrue(
				portletException.getCause() instanceof
					PrincipalException.MustBeCompanyAdmin);
		}

		_assertBackgroundTask(
			_inProgressBackgroundTask, false,
			BackgroundTaskConstants.STATUS_IN_PROGRESS);

		_completedBackgroundTask = _addBackgroundTask(
			true, BackgroundTaskConstants.STATUS_SUCCESSFUL,
			"com.liferay.cms.migration.web.internal.background.task." +
				"CMSMigrationBackgroundTaskExecutor");
		_newBackgroundTask = _addBackgroundTask(
			false, BackgroundTaskConstants.STATUS_NEW,
			"com.liferay.cms.migration.web.internal.background.task." +
				"CMSMigrationBackgroundTaskExecutor");
		_queuedBackgroundTask = _addBackgroundTask(
			false, BackgroundTaskConstants.STATUS_QUEUED,
			"com.liferay.cms.migration.web.internal.background.task." +
				"CMSMigrationBackgroundTaskExecutor");

		for (BackgroundTask backgroundTask :
				new BackgroundTask[] {
					_completedBackgroundTask, _inProgressBackgroundTask,
					_newBackgroundTask, _queuedBackgroundTask
				}) {

			_processAction(
				backgroundTask, PermissionThreadLocal.getPermissionChecker());
		}

		_assertBackgroundTask(
			_completedBackgroundTask, false,
			BackgroundTaskConstants.STATUS_SUCCESSFUL);
		_assertBackgroundTask(
			_inProgressBackgroundTask, true,
			BackgroundTaskConstants.STATUS_CANCELLED);
		_assertBackgroundTask(
			_newBackgroundTask, true, BackgroundTaskConstants.STATUS_CANCELLED);
		_assertBackgroundTask(
			_queuedBackgroundTask, true,
			BackgroundTaskConstants.STATUS_CANCELLED);

		_otherExecutorBackgroundTask = _addBackgroundTask(
			false, BackgroundTaskConstants.STATUS_IN_PROGRESS,
			RandomTestUtil.randomString());

		try {
			_processAction(
				_otherExecutorBackgroundTask,
				PermissionThreadLocal.getPermissionChecker());

			Assert.fail();
		}
		catch (PortletException portletException) {
			Assert.assertTrue(
				portletException.getCause() instanceof PrincipalException);
		}

		_assertBackgroundTask(
			_otherExecutorBackgroundTask, false,
			BackgroundTaskConstants.STATUS_IN_PROGRESS);
	}

	private BackgroundTask _addBackgroundTask(
			boolean completed, int status, String taskExecutorClassName)
		throws Exception {

		BackgroundTask backgroundTask =
			_backgroundTaskLocalService.createBackgroundTask(
				_counterLocalService.increment());

		backgroundTask.setGroupId(_company.getGroupId());
		backgroundTask.setCompanyId(_company.getCompanyId());
		backgroundTask.setUserId(TestPropsValues.getUserId());
		backgroundTask.setCreateDate(new Date());
		backgroundTask.setName(RandomTestUtil.randomString());
		backgroundTask.setTaskExecutorClassName(taskExecutorClassName);
		backgroundTask.setTaskContextMap(new HashMap<>());
		backgroundTask.setCompleted(completed);
		backgroundTask.setStatus(status);

		return _backgroundTaskLocalService.updateBackgroundTask(backgroundTask);
	}

	private void _assertBackgroundTask(
			BackgroundTask backgroundTask, boolean cancelled, int status)
		throws Exception {

		backgroundTask = _backgroundTaskLocalService.getBackgroundTask(
			backgroundTask.getBackgroundTaskId());

		Assert.assertEquals(
			cancelled,
			MapUtil.getBoolean(
				backgroundTask.getTaskContextMap(), "cancelled"));
		Assert.assertEquals(status, backgroundTask.getStatus());
	}

	private void _processAction(
			BackgroundTask backgroundTask, PermissionChecker permissionChecker)
		throws Exception {

		MockLiferayPortletActionRequest mockLiferayPortletActionRequest =
			new MockLiferayPortletActionRequest();

		ThemeDisplay themeDisplay = new ThemeDisplay();

		themeDisplay.setCompany(_company);
		themeDisplay.setPermissionChecker(permissionChecker);

		mockLiferayPortletActionRequest.setAttribute(
			WebKeys.THEME_DISPLAY, themeDisplay);

		mockLiferayPortletActionRequest.setParameter(
			"backgroundTaskId",
			String.valueOf(backgroundTask.getBackgroundTaskId()));

		_mvcActionCommand.processAction(
			mockLiferayPortletActionRequest,
			new MockLiferayPortletActionResponse());
	}

	@Inject
	private BackgroundTaskLocalService _backgroundTaskLocalService;

	private Company _company;

	@Inject
	private CompanyLocalService _companyLocalService;

	@DeleteAfterTestRun
	private BackgroundTask _completedBackgroundTask;

	@Inject
	private CounterLocalService _counterLocalService;

	@DeleteAfterTestRun
	private BackgroundTask _inProgressBackgroundTask;

	@Inject(filter = "mvc.command.name=/cms_migration/cancel_cms_migration")
	private MVCActionCommand _mvcActionCommand;

	@DeleteAfterTestRun
	private BackgroundTask _newBackgroundTask;

	@DeleteAfterTestRun
	private BackgroundTask _otherExecutorBackgroundTask;

	@DeleteAfterTestRun
	private BackgroundTask _queuedBackgroundTask;

	@DeleteAfterTestRun
	private User _user;

}