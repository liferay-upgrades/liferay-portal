/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.migration.structure;

import com.liferay.batch.engine.unit.BatchEngineUnit;
import com.liferay.batch.engine.unit.BatchEngineUnitConfiguration;
import com.liferay.batch.engine.unit.BatchEngineUnitMetaInfo;
import com.liferay.batch.engine.unit.BatchEngineUnitProcessor;
import com.liferay.batch.engine.unit.BatchEngineUnitReader;
import com.liferay.cms.migration.web.internal.migration.CMSMigrationContext;
import com.liferay.object.constants.ObjectFolderConstants;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectFolder;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectFolderLocalService;
import com.liferay.petra.function.transform.TransformUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.module.util.BundleUtil;

import java.io.IOException;
import java.io.InputStream;

import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;

/**
 * @author Renato Cesar Pinheiro
 */
public class CMSBatchEngineUnitImporter {

	public CMSBatchEngineUnitImporter(
		BatchEngineUnitProcessor batchEngineUnitProcessor,
		BatchEngineUnitReader batchEngineUnitReader,
		BundleContext bundleContext,
		ObjectDefinitionLocalService objectDefinitionLocalService,
		ObjectFolderLocalService objectFolderLocalService) {

		_batchEngineUnitProcessor = batchEngineUnitProcessor;
		_batchEngineUnitReader = batchEngineUnitReader;
		_bundleContext = bundleContext;
		_objectDefinitionLocalService = objectDefinitionLocalService;
		_objectFolderLocalService = objectFolderLocalService;
	}

	public void importBatchEngineUnits(CMSMigrationContext cmsMigrationContext)
		throws Exception {

		if (_isImported(cmsMigrationContext.getCompanyId())) {
			return;
		}

		Bundle bundle = BundleUtil.getBundle(
			_bundleContext, "com.liferay.site.initializer.cms");

		if (bundle == null) {
			throw new PortalException(
				"Unable to get the CMS site initializer bundle");
		}

		if (_log.isInfoEnabled()) {
			_log.info(
				"Importing the CMS batch engine units for company " +
					cmsMigrationContext.getCompanyId());
		}

		_batchEngineUnitProcessor.processBatchEngineUnits(
			TransformUtil.transform(
				_batchEngineUnitReader.getBatchEngineUnits(bundle),
				batchEngineUnit -> new CompanyBatchEngineUnitWrapper(
					batchEngineUnit, cmsMigrationContext.getCompanyId())));

		if (!_isImported(cmsMigrationContext.getCompanyId())) {
			throw new PortalException(
				"Unable to import the CMS batch engine units for company " +
					cmsMigrationContext.getCompanyId());
		}
	}

	private boolean _isImported(long companyId) {
		for (String externalReferenceCode :
				new String[] {"L_CMS_BASIC_DOCUMENT", "L_CMS_EXTERNAL_VIDEO"}) {

			ObjectDefinition objectDefinition =
				_objectDefinitionLocalService.
					fetchObjectDefinitionByExternalReferenceCode(
						externalReferenceCode, companyId);

			if ((objectDefinition == null) || !objectDefinition.isApproved()) {
				return false;
			}
		}

		for (String externalReferenceCode :
				new String[] {
					ObjectFolderConstants.
						EXTERNAL_REFERENCE_CODE_CONTENT_STRUCTURES,
					ObjectFolderConstants.EXTERNAL_REFERENCE_CODE_FILE_TYPES,
					ObjectFolderConstants.
						EXTERNAL_REFERENCE_CODE_STRUCTURE_REPEATABLE_GROUPS
				}) {

			ObjectFolder objectFolder =
				_objectFolderLocalService.
					fetchObjectFolderByExternalReferenceCode(
						externalReferenceCode, companyId);

			if (objectFolder == null) {
				return false;
			}
		}

		return true;
	}

	private static final Log _log = LogFactoryUtil.getLog(
		CMSBatchEngineUnitImporter.class);

	private final BatchEngineUnitProcessor _batchEngineUnitProcessor;
	private final BatchEngineUnitReader _batchEngineUnitReader;
	private final BundleContext _bundleContext;
	private final ObjectDefinitionLocalService _objectDefinitionLocalService;
	private final ObjectFolderLocalService _objectFolderLocalService;

	private static class CompanyBatchEngineUnitWrapper
		implements BatchEngineUnit {

		public CompanyBatchEngineUnitWrapper(
			BatchEngineUnit batchEngineUnit, long companyId) {

			_batchEngineUnit = batchEngineUnit;
			_companyId = companyId;
		}

		@Override
		public BatchEngineUnitConfiguration getBatchEngineUnitConfiguration()
			throws IOException {

			BatchEngineUnitConfiguration batchEngineUnitConfiguration =
				_batchEngineUnit.getBatchEngineUnitConfiguration();

			return new BatchEngineUnitConfiguration() {
				{
					setCallbackURL(
						batchEngineUnitConfiguration.getCallbackURL());
					setClassName(batchEngineUnitConfiguration.getClassName());
					setCompanyId(_companyId);
					setFieldNameMappingMap(
						batchEngineUnitConfiguration.getFieldNameMappingMap());
					setMultiCompany(
						batchEngineUnitConfiguration.isMultiCompany());
					setParameters(batchEngineUnitConfiguration.getParameters());
					setTaskItemDelegateName(
						batchEngineUnitConfiguration.getTaskItemDelegateName());
					setUserId(batchEngineUnitConfiguration.getUserId());
					setVersion(batchEngineUnitConfiguration.getVersion());
				}
			};
		}

		@Override
		public BatchEngineUnitMetaInfo getBatchEngineUnitMetaInfo()
			throws IOException {

			BatchEngineUnitMetaInfo batchEngineUnitMetaInfo =
				_batchEngineUnit.getBatchEngineUnitMetaInfo();

			return new BatchEngineUnitMetaInfo(
				batchEngineUnitMetaInfo.isAdvanced(), _companyId,
				batchEngineUnitMetaInfo.getFeatureFlagKey(),
				batchEngineUnitMetaInfo.isMultiCompany(),
				batchEngineUnitMetaInfo.getPaths());
		}

		@Override
		public InputStream getConfigurationInputStream() throws IOException {
			return _batchEngineUnit.getConfigurationInputStream();
		}

		@Override
		public String getDataFileName() {
			return _batchEngineUnit.getDataFileName();
		}

		@Override
		public InputStream getDataInputStream() throws IOException {
			return _batchEngineUnit.getDataInputStream();
		}

		@Override
		public String getFileName() {
			return _batchEngineUnit.getFileName();
		}

		@Override
		public boolean isValid() {
			return _batchEngineUnit.isValid();
		}

		private final BatchEngineUnit _batchEngineUnit;
		private final long _companyId;

	}

}