/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.migration.content;

import com.liferay.cms.migration.web.internal.constants.CMSMigrationConstants;
import com.liferay.cms.migration.web.internal.migration.CMSMigrationContext;
import com.liferay.document.library.kernel.model.DLFolder;
import com.liferay.document.library.kernel.model.DLFolderConstants;
import com.liferay.document.library.kernel.service.DLFolderLocalService;
import com.liferay.journal.constants.JournalFolderConstants;
import com.liferay.journal.model.JournalFolder;
import com.liferay.journal.service.JournalFolderLocalService;
import com.liferay.object.constants.ObjectEntryFolderConstants;
import com.liferay.object.model.ObjectEntryFolder;
import com.liferay.object.service.ObjectEntryFolderLocalService;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.ModelHintsUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.LocaleUtil;

/**
 * Recreates the Web Content and Documents and Media folder trees as object
 * entry folders under the space's Contents and Files root folders.
 *
 * @author Lino Alves
 */
public class FolderMigrator {

	public FolderMigrator(
		DLFolderLocalService dlFolderLocalService,
		JournalFolderLocalService journalFolderLocalService,
		ObjectEntryFolderLocalService objectEntryFolderLocalService) {

		_dlFolderLocalService = dlFolderLocalService;
		_journalFolderLocalService = journalFolderLocalService;
		_objectEntryFolderLocalService = objectEntryFolderLocalService;
	}

	public void migrateDLFolders(CMSMigrationContext cmsMigrationContext)
		throws PortalException {

		ObjectEntryFolder objectEntryFolder = _getRootObjectEntryFolder(
			cmsMigrationContext,
			ObjectEntryFolderConstants.EXTERNAL_REFERENCE_CODE_FILES);

		cmsMigrationContext.addFolderId(
			DLFolder.class.getName(),
			DLFolderConstants.DEFAULT_PARENT_FOLDER_ID,
			objectEntryFolder.getObjectEntryFolderId());

		_migrateDLFolders(
			cmsMigrationContext, DLFolderConstants.DEFAULT_PARENT_FOLDER_ID,
			objectEntryFolder.getObjectEntryFolderId());
	}

	public void migrateJournalFolders(CMSMigrationContext cmsMigrationContext)
		throws PortalException {

		ObjectEntryFolder objectEntryFolder = _getRootObjectEntryFolder(
			cmsMigrationContext,
			ObjectEntryFolderConstants.EXTERNAL_REFERENCE_CODE_CONTENTS);

		cmsMigrationContext.addFolderId(
			JournalFolder.class.getName(),
			JournalFolderConstants.DEFAULT_PARENT_FOLDER_ID,
			objectEntryFolder.getObjectEntryFolderId());

		_migrateJournalFolders(
			cmsMigrationContext,
			JournalFolderConstants.DEFAULT_PARENT_FOLDER_ID,
			objectEntryFolder.getObjectEntryFolderId());
	}

	public void registerDLRootFolder(CMSMigrationContext cmsMigrationContext)
		throws PortalException {

		ObjectEntryFolder objectEntryFolder = _getRootObjectEntryFolder(
			cmsMigrationContext,
			ObjectEntryFolderConstants.EXTERNAL_REFERENCE_CODE_FILES);

		cmsMigrationContext.addFolderId(
			DLFolder.class.getName(),
			DLFolderConstants.DEFAULT_PARENT_FOLDER_ID,
			objectEntryFolder.getObjectEntryFolderId());
	}

	private String _appendSuffix(int maxLength, String name, String suffix) {
		if ((name.length() + suffix.length()) > maxLength) {
			name = name.substring(0, maxLength - suffix.length());
		}

		return name + suffix;
	}

	private ObjectEntryFolder _getOrAddObjectEntryFolder(
			CMSMigrationContext cmsMigrationContext, String description,
			String externalReferenceCode, long folderId, String name,
			long parentObjectEntryFolderId)
		throws PortalException {

		ObjectEntryFolder objectEntryFolder =
			_objectEntryFolderLocalService.
				fetchObjectEntryFolderByExternalReferenceCode(
					externalReferenceCode,
					cmsMigrationContext.getDepotGroupId(),
					cmsMigrationContext.getCompanyId());

		if (objectEntryFolder != null) {
			return objectEntryFolder;
		}

		cmsMigrationContext.getCMSMigrationReport(
		).increment(
			CMSMigrationConstants.PHASE_FOLDERS
		);

		int maxLength = ModelHintsUtil.getMaxLength(
			ObjectEntryFolder.class.getName(), "name");

		String objectEntryFolderName = name;

		String folderIdSuffix = StringPool.DASH + folderId;

		if (name.length() > maxLength) {
			cmsMigrationContext.getCMSMigrationReport(
			).addWarning(
				"Truncated the name of the folder " + name
			);

			objectEntryFolderName = _appendSuffix(
				maxLength, name, folderIdSuffix);
		}

		ObjectEntryFolder duplicateObjectEntryFolder =
			_objectEntryFolderLocalService.fetchObjectEntryFolder(
				cmsMigrationContext.getDepotGroupId(),
				cmsMigrationContext.getCompanyId(), parentObjectEntryFolderId,
				objectEntryFolderName);

		String label = name;

		if (duplicateObjectEntryFolder != null) {
			Group sourceGroup = cmsMigrationContext.getSourceGroup();

			String suffix = StringBundler.concat(
				" (",
				sourceGroup.getDescriptiveName(LocaleUtil.getSiteDefault()),
				")");

			if (suffix.length() <= maxLength) {
				objectEntryFolderName = _appendSuffix(maxLength, name, suffix);

				duplicateObjectEntryFolder =
					_objectEntryFolderLocalService.fetchObjectEntryFolder(
						cmsMigrationContext.getDepotGroupId(),
						cmsMigrationContext.getCompanyId(),
						parentObjectEntryFolderId, objectEntryFolderName);
			}

			for (int i = 0; duplicateObjectEntryFolder != null; i++) {
				suffix = folderIdSuffix;

				if (i > 0) {
					suffix = folderIdSuffix + StringPool.DASH + i;
				}

				objectEntryFolderName = _appendSuffix(maxLength, name, suffix);

				duplicateObjectEntryFolder =
					_objectEntryFolderLocalService.fetchObjectEntryFolder(
						cmsMigrationContext.getDepotGroupId(),
						cmsMigrationContext.getCompanyId(),
						parentObjectEntryFolderId, objectEntryFolderName);
			}

			label = name + suffix;

			cmsMigrationContext.getCMSMigrationReport(
			).addWarning(
				StringBundler.concat(
					"Renamed the folder ", name, " to ", objectEntryFolderName,
					" because the parent folder already has a folder named ",
					name)
			);
		}

		return _objectEntryFolderLocalService.addObjectEntryFolder(
			externalReferenceCode, cmsMigrationContext.getDepotGroupId(),
			cmsMigrationContext.getUserId(), parentObjectEntryFolderId,
			description,
			HashMapBuilder.put(
				LocaleUtil.getSiteDefault(), label
			).build(),
			objectEntryFolderName, cmsMigrationContext.getServiceContext());
	}

	private ObjectEntryFolder _getRootObjectEntryFolder(
			CMSMigrationContext cmsMigrationContext,
			String externalReferenceCode)
		throws PortalException {

		return _objectEntryFolderLocalService.
			getObjectEntryFolderByExternalReferenceCode(
				externalReferenceCode, cmsMigrationContext.getDepotGroupId(),
				cmsMigrationContext.getCompanyId());
	}

	private void _migrateDLFolders(
			CMSMigrationContext cmsMigrationContext, long parentFolderId,
			long parentObjectEntryFolderId)
		throws PortalException {

		for (DLFolder dlFolder :
				_dlFolderLocalService.getFolders(
					cmsMigrationContext.getSourceGroupId(), parentFolderId,
					false)) {

			if (dlFolder.isHidden()) {
				continue;
			}

			ObjectEntryFolder objectEntryFolder = _getOrAddObjectEntryFolder(
				cmsMigrationContext, dlFolder.getDescription(),
				CMSMigrationConstants.EXTERNAL_REFERENCE_CODE_PREFIX_DL_FOLDER +
					dlFolder.getFolderId(),
				dlFolder.getFolderId(), dlFolder.getName(),
				parentObjectEntryFolderId);

			cmsMigrationContext.addFolderId(
				DLFolder.class.getName(), dlFolder.getFolderId(),
				objectEntryFolder.getObjectEntryFolderId());

			_migrateDLFolders(
				cmsMigrationContext, dlFolder.getFolderId(),
				objectEntryFolder.getObjectEntryFolderId());
		}
	}

	private void _migrateJournalFolders(
			CMSMigrationContext cmsMigrationContext, long parentFolderId,
			long parentObjectEntryFolderId)
		throws PortalException {

		for (JournalFolder journalFolder :
				_journalFolderLocalService.getFolders(
					cmsMigrationContext.getSourceGroupId(), parentFolderId)) {

			ObjectEntryFolder objectEntryFolder = _getOrAddObjectEntryFolder(
				cmsMigrationContext, journalFolder.getDescription(),
				CMSMigrationConstants.
					EXTERNAL_REFERENCE_CODE_PREFIX_JOURNAL_FOLDER +
						journalFolder.getFolderId(),
				journalFolder.getFolderId(), journalFolder.getName(),
				parentObjectEntryFolderId);

			cmsMigrationContext.addFolderId(
				JournalFolder.class.getName(), journalFolder.getFolderId(),
				objectEntryFolder.getObjectEntryFolderId());

			_migrateJournalFolders(
				cmsMigrationContext, journalFolder.getFolderId(),
				objectEntryFolder.getObjectEntryFolderId());
		}
	}

	private final DLFolderLocalService _dlFolderLocalService;
	private final JournalFolderLocalService _journalFolderLocalService;
	private final ObjectEntryFolderLocalService _objectEntryFolderLocalService;

}