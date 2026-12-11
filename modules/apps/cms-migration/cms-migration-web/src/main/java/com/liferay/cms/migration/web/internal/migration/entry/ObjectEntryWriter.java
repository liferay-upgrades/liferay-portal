/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.migration.entry;

import com.liferay.asset.kernel.model.AssetEntry;
import com.liferay.asset.kernel.service.AssetEntryLocalService;
import com.liferay.cms.migration.web.internal.constants.CMSMigrationConstants;
import com.liferay.cms.migration.web.internal.migration.CMSMigrationContext;
import com.liferay.cms.migration.web.internal.migration.structure.CMSMigrationDDMFormFieldUtil;
import com.liferay.dynamic.data.mapping.model.DDMFormField;
import com.liferay.object.constants.ObjectFieldConstants;
import com.liferay.object.constants.ObjectFieldSettingConstants;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectEntry;
import com.liferay.object.model.ObjectField;
import com.liferay.object.model.ObjectFieldSetting;
import com.liferay.object.model.ObjectRelationship;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.object.service.ObjectFieldLocalService;
import com.liferay.object.service.ObjectFieldSettingLocalService;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.language.Language;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.util.ArrayUtil;
import com.liferay.portal.kernel.util.DateUtil;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.MapUtil;
import com.liferay.portal.kernel.util.Portal;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.workflow.WorkflowConstants;

import java.io.Serializable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Adds or updates the object entry that replaces a classic content item. The
 * entry is keyed by an external reference code derived from its source, so a
 * second run updates the entry instead of duplicating it, restoring it first
 * if it was moved to the recycle bin. The entry is written by the user who
 * runs the migration, because attachments are stored per user, and then
 * attributed to the author of the classic item.
 *
 * @author Lino Alves
 */
public class ObjectEntryWriter {

	public ObjectEntryWriter(
		AssetEntryLocalService assetEntryLocalService, Language language,
		ObjectEntryLocalService objectEntryLocalService,
		ObjectFieldLocalService objectFieldLocalService,
		ObjectFieldSettingLocalService objectFieldSettingLocalService,
		Portal portal, ResourcePermissionMigrator resourcePermissionMigrator,
		UserLocalService userLocalService) {

		_assetEntryLocalService = assetEntryLocalService;
		_language = language;
		_objectEntryLocalService = objectEntryLocalService;
		_objectFieldLocalService = objectFieldLocalService;
		_objectFieldSettingLocalService = objectFieldSettingLocalService;
		_portal = portal;
		_resourcePermissionMigrator = resourcePermissionMigrator;
		_userLocalService = userLocalService;
	}

	public void deleteRepeatableGroupItems(
			CMSMigrationContext cmsMigrationContext, DDMFormField ddmFormField,
			ObjectEntry objectEntry, ObjectRelationship objectRelationship)
		throws PortalException {

		_deleteRepeatableGroupItems(
			ddmFormField, cmsMigrationContext.getDepotGroupId(), 0, objectEntry,
			objectRelationship.getObjectDefinitionId2());
	}

	public ObjectEntry fetchRestoredObjectEntry(
			CMSMigrationContext cmsMigrationContext,
			String externalReferenceCode, ObjectDefinition objectDefinition)
		throws PortalException {

		ObjectEntry objectEntry = _objectEntryLocalService.fetchObjectEntry(
			externalReferenceCode, cmsMigrationContext.getDepotGroupId(),
			objectDefinition.getObjectDefinitionId());

		if ((objectEntry == null) || !objectEntry.isInTrash()) {
			return objectEntry;
		}

		try {
			objectEntry = _objectEntryLocalService.restoreObjectEntryFromTrash(
				cmsMigrationContext.getUserId(), objectEntry,
				cmsMigrationContext.getServiceContext());
		}
		catch (PortalException portalException) {
			cmsMigrationContext.getCMSMigrationReport(
			).addWarning(
				StringBundler.concat(
					"Kept the entry ", externalReferenceCode,
					" in the recycle bin because it could not be restored: ",
					portalException.getMessage())
			);

			return objectEntry;
		}

		cmsMigrationContext.getCMSMigrationReport(
		).addWarning(
			StringBundler.concat(
				"Restored the entry ", externalReferenceCode,
				" from the recycle bin")
		);

		return objectEntry;
	}

	public boolean isUnchangedObjectEntry(
		boolean approved, String className, long classPK, Date modifiedDate,
		ObjectDefinition objectDefinition, ObjectEntry objectEntry,
		long objectEntryFolderId) {

		if ((objectEntry == null) || (objectEntry.isDraft() == approved) ||
			(objectEntry.getObjectEntryFolderId() != objectEntryFolderId) ||
			!DateUtil.equals(objectEntry.getModifiedDate(), modifiedDate) ||
			!_isUnchangedAssetEntry(
				className, classPK, objectDefinition, objectEntry)) {

			return false;
		}

		return true;
	}

	public void putSmallImageURL(
		CMSMigrationContext cmsMigrationContext, String externalReferenceCode,
		ObjectDefinition objectDefinition, String smallImageURL,
		Map<String, Serializable> values) {

		ObjectField objectField = _objectFieldLocalService.fetchObjectField(
			objectDefinition.getObjectDefinitionId(),
			CMSMigrationConstants.OBJECT_FIELD_NAME_SMALL_IMAGE_URL);

		if ((objectField != null) &&
			objectField.compareBusinessType(
				ObjectFieldConstants.BUSINESS_TYPE_TEXT)) {

			ObjectFieldSetting objectFieldSetting =
				_objectFieldSettingLocalService.fetchObjectFieldSetting(
					objectField.getObjectFieldId(),
					ObjectFieldSettingConstants.NAME_MAX_LENGTH);

			int maxLength = 280;

			if (objectFieldSetting != null) {
				maxLength = GetterUtil.getInteger(
					objectFieldSetting.getValue());
			}

			if (smallImageURL.length() > maxLength) {
				cmsMigrationContext.getCMSMigrationReport(
				).addWarning(
					StringBundler.concat(
						"Skipped the small image URL of the entry ",
						externalReferenceCode, " because it exceeds ",
						maxLength, " characters")
				);

				return;
			}
		}

		values.put(
			CMSMigrationConstants.OBJECT_FIELD_NAME_SMALL_IMAGE_URL,
			smallImageURL);
	}

	public void registerUnchangedObjectEntry(
		String className, long classPK, CMSMigrationContext cmsMigrationContext,
		ObjectEntry objectEntry) {

		cmsMigrationContext.addObjectEntry(className, classPK, objectEntry);

		cmsMigrationContext.getCMSMigrationReport(
		).increment(
			"unchanged-entries"
		);
	}

	public ObjectEntry write(
			CMSMigrationContext cmsMigrationContext, String className,
			long classPK, ObjectDefinition objectDefinition,
			long objectEntryFolderId, String externalReferenceCode, long userId,
			String defaultLanguageId, Map<String, Serializable> values,
			Map<String, String> friendlyURLMap, Date createDate,
			Date modifiedDate, boolean approved)
		throws PortalException {

		long depotGroupId = cmsMigrationContext.getDepotGroupId();

		String availableDefaultLanguageId = _getAvailableDefaultLanguageId(
			defaultLanguageId, depotGroupId, values);

		List<JSONObject> copiedTextJSONObjects = new ArrayList<>();
		List<JSONObject> droppedTextJSONObjects = new ArrayList<>();
		List<JSONObject> skippedTextJSONObjects = new ArrayList<>();

		_putAvailableLocalizedValues(
			availableDefaultLanguageId, copiedTextJSONObjects,
			defaultLanguageId, droppedTextJSONObjects, StringPool.BLANK,
			depotGroupId, skippedTextJSONObjects, values);

		values.put("externalReferenceCode", externalReferenceCode);

		ServiceContext serviceContext = _getServiceContext(
			approved, cmsMigrationContext);

		AssetEntry assetEntry = _assetEntryLocalService.fetchEntry(
			className, classPK);

		if (assetEntry != null) {
			serviceContext.setAssetCategoryIds(assetEntry.getCategoryIds());
			serviceContext.setAssetPriority(assetEntry.getPriority());
			serviceContext.setAssetTagNames(assetEntry.getTagNames());

			if (assetEntry.getPublishDate() != null) {
				values.putIfAbsent("displayDate", assetEntry.getPublishDate());
			}
		}

		if (MapUtil.isNotEmpty(friendlyURLMap)) {
			serviceContext.setAttribute(
				"friendlyUrlMap",
				_getAvailableLocalizedValues(
					availableDefaultLanguageId, copiedTextJSONObjects,
					defaultLanguageId, droppedTextJSONObjects, "friendlyURL",
					depotGroupId, friendlyURLMap, skippedTextJSONObjects));
		}

		ObjectEntry objectEntry = _objectEntryLocalService.fetchObjectEntry(
			externalReferenceCode, depotGroupId,
			objectDefinition.getObjectDefinitionId());

		if (objectEntry == null) {
			objectEntry = _objectEntryLocalService.addObjectEntry(
				depotGroupId, serviceContext.getUserId(),
				objectDefinition.getObjectDefinitionId(), objectEntryFolderId,
				availableDefaultLanguageId, values, serviceContext);

			if (!availableDefaultLanguageId.equals(defaultLanguageId)) {
				cmsMigrationContext.getCMSMigrationReport(
				).addChangedDefaultLanguage(
					objectEntry.getObjectEntryId(), defaultLanguageId,
					availableDefaultLanguageId, objectEntry.getTitleValue()
				);
			}
		}
		else {
			objectEntry = _objectEntryLocalService.updateObjectEntry(
				serviceContext.getUserId(), objectEntry.getObjectEntryId(),
				objectEntryFolderId, values, serviceContext);
		}

		User user = _userLocalService.fetchUser(userId);

		if ((user != null) && !user.isGuestUser()) {
			objectEntry.setUserId(user.getUserId());
			objectEntry.setUserName(user.getFullName());
		}

		if (createDate != null) {
			objectEntry.setCreateDate(createDate);
		}

		if (modifiedDate != null) {
			objectEntry.setModifiedDate(modifiedDate);
		}

		_updateAssetEntryDates(objectDefinition, objectEntry);

		objectEntry = _objectEntryLocalService.updateObjectEntry(objectEntry);

		cmsMigrationContext.getCMSMigrationReport(
		).addCopiedTexts(
			copiedTextJSONObjects, objectEntry.getObjectEntryId(),
			objectEntry.getTitleValue()
		);

		cmsMigrationContext.getCMSMigrationReport(
		).addDroppedTexts(
			droppedTextJSONObjects, objectEntry.getObjectEntryId(),
			objectEntry.getTitleValue()
		);

		cmsMigrationContext.getCMSMigrationReport(
		).addSkippedTexts(
			skippedTextJSONObjects, objectEntry.getObjectEntryId(),
			objectEntry.getTitleValue()
		);

		long groupId = cmsMigrationContext.getSourceGroupId();

		if (assetEntry != null) {
			groupId = assetEntry.getGroupId();
		}

		_resourcePermissionMigrator.migrate(
			cmsMigrationContext, className, classPK, groupId, objectDefinition,
			objectEntry);

		cmsMigrationContext.addObjectEntry(className, classPK, objectEntry);

		return objectEntry;
	}

	public List<ObjectEntry> writeRepeatableGroupItems(
			boolean approved, CMSMigrationContext cmsMigrationContext,
			DDMFormField ddmFormField,
			List<ObjectEntryValues> itemObjectEntryValuesList,
			Date modifiedDate, ObjectEntry objectEntry)
		throws PortalException {

		List<ObjectEntry> itemObjectEntries = new ArrayList<>();

		String defaultLanguageId = objectEntry.getDefaultLanguageId();

		long depotGroupId = cmsMigrationContext.getDepotGroupId();

		ObjectRelationship objectRelationship =
			cmsMigrationContext.getRepeatableGroupObjectRelationship(
				ddmFormField, objectEntry.getObjectDefinitionId());

		ObjectField objectField = _objectFieldLocalService.getObjectField(
			objectRelationship.getObjectFieldId2());

		long repeatableGroupObjectDefinitionId =
			objectRelationship.getObjectDefinitionId2();

		ServiceContext serviceContext = _getServiceContext(
			approved, cmsMigrationContext);

		List<JSONObject> copiedTextJSONObjects = new ArrayList<>();
		List<JSONObject> droppedTextJSONObjects = new ArrayList<>();
		List<JSONObject> skippedTextJSONObjects = new ArrayList<>();

		for (int i = 0; i < itemObjectEntryValuesList.size(); i++) {
			ObjectEntryValues itemObjectEntryValues =
				itemObjectEntryValuesList.get(i);

			Map<String, Serializable> values = new HashMap<>(
				itemObjectEntryValues.getValues());

			_putAvailableLocalizedValues(
				defaultLanguageId, copiedTextJSONObjects, defaultLanguageId,
				droppedTextJSONObjects,
				StringBundler.concat(ddmFormField.getName(), " ", i + 1, " > "),
				depotGroupId, skippedTextJSONObjects, values);

			String externalReferenceCode =
				CMSMigrationDDMFormFieldUtil.
					getRepeatableGroupItemExternalReferenceCode(
						ddmFormField, i,
						objectEntry.getExternalReferenceCode());

			values.put("externalReferenceCode", externalReferenceCode);

			values.put(objectField.getName(), objectEntry.getObjectEntryId());

			ObjectEntry itemObjectEntry =
				_objectEntryLocalService.fetchObjectEntry(
					externalReferenceCode, depotGroupId,
					repeatableGroupObjectDefinitionId);

			if (itemObjectEntry == null) {
				itemObjectEntry = _objectEntryLocalService.addObjectEntry(
					depotGroupId, serviceContext.getUserId(),
					repeatableGroupObjectDefinitionId,
					objectEntry.getObjectEntryFolderId(), defaultLanguageId,
					values, serviceContext);
			}
			else {
				itemObjectEntry = _objectEntryLocalService.updateObjectEntry(
					serviceContext.getUserId(),
					itemObjectEntry.getObjectEntryId(),
					objectEntry.getObjectEntryFolderId(), values,
					serviceContext);
			}

			itemObjectEntry.setUserId(objectEntry.getUserId());
			itemObjectEntry.setUserName(objectEntry.getUserName());
			itemObjectEntry.setCreateDate(objectEntry.getCreateDate());
			itemObjectEntry.setModifiedDate(modifiedDate);

			itemObjectEntries.add(
				_objectEntryLocalService.updateObjectEntry(itemObjectEntry));
		}

		cmsMigrationContext.getCMSMigrationReport(
		).addCopiedTexts(
			copiedTextJSONObjects, objectEntry.getObjectEntryId(),
			objectEntry.getTitleValue()
		);

		cmsMigrationContext.getCMSMigrationReport(
		).addDroppedTexts(
			droppedTextJSONObjects, objectEntry.getObjectEntryId(),
			objectEntry.getTitleValue()
		);

		cmsMigrationContext.getCMSMigrationReport(
		).addSkippedTexts(
			skippedTextJSONObjects, objectEntry.getObjectEntryId(),
			objectEntry.getTitleValue()
		);

		_deleteRepeatableGroupItems(
			ddmFormField, depotGroupId, itemObjectEntryValuesList.size(),
			objectEntry, repeatableGroupObjectDefinitionId);

		return itemObjectEntries;
	}

	private void _deleteRepeatableGroupItems(
			DDMFormField ddmFormField, long depotGroupId, int index,
			ObjectEntry objectEntry, long repeatableGroupObjectDefinitionId)
		throws PortalException {

		ObjectEntry itemObjectEntry = null;

		do {
			itemObjectEntry = _objectEntryLocalService.fetchObjectEntry(
				CMSMigrationDDMFormFieldUtil.
					getRepeatableGroupItemExternalReferenceCode(
						ddmFormField, index,
						objectEntry.getExternalReferenceCode()),
				depotGroupId, repeatableGroupObjectDefinitionId);

			if (itemObjectEntry != null) {
				_objectEntryLocalService.deleteObjectEntry(itemObjectEntry);
			}

			index++;
		}
		while (itemObjectEntry != null);
	}

	private String _getAvailableDefaultLanguageId(
			String defaultLanguageId, long groupId,
			Map<String, Serializable> values)
		throws PortalException {

		if (_language.isAvailableLocale(groupId, defaultLanguageId)) {
			return defaultLanguageId;
		}

		Set<String> languageIds = new TreeSet<>();

		for (Map.Entry<String, Serializable> entry : values.entrySet()) {
			String key = entry.getKey();

			if (key.endsWith("_i18n") && (entry.getValue() instanceof Map)) {
				Map<String, Serializable> localizedValues =
					(Map<String, Serializable>)entry.getValue();

				languageIds.addAll(localizedValues.keySet());
			}
		}

		String siteDefaultLanguageId = _language.getLanguageId(
			_portal.getSiteDefaultLocale(groupId));

		if (languageIds.contains(siteDefaultLanguageId)) {
			return siteDefaultLanguageId;
		}

		for (String languageId : languageIds) {
			if (_language.isAvailableLocale(groupId, languageId)) {
				return languageId;
			}
		}

		return siteDefaultLanguageId;
	}

	private <T> HashMap<String, T> _getAvailableLocalizedValues(
		String availableDefaultLanguageId,
		List<JSONObject> copiedTextJSONObjects, String defaultLanguageId,
		List<JSONObject> droppedTextJSONObjects, String fieldName, long groupId,
		Map<String, T> localizedValues,
		List<JSONObject> skippedTextJSONObjects) {

		HashMap<String, T> availableLocalizedValues = new HashMap<>();

		for (Map.Entry<String, T> entry : localizedValues.entrySet()) {
			String languageId = entry.getKey();

			if (_language.isAvailableLocale(groupId, languageId)) {
				availableLocalizedValues.put(languageId, entry.getValue());
			}
			else if (Validator.isNotNull(entry.getValue()) &&
					 (!languageId.equals(defaultLanguageId) ||
					  Validator.isNotNull(
						  localizedValues.get(availableDefaultLanguageId)))) {

				droppedTextJSONObjects.add(
					JSONUtil.put(
						"fieldName", fieldName
					).put(
						"languageId", languageId
					));
			}
		}

		if (Validator.isNotNull(
				availableLocalizedValues.get(availableDefaultLanguageId))) {

			return availableLocalizedValues;
		}

		if (Validator.isNull(localizedValues.get(defaultLanguageId))) {
			Set<String> keptLanguageIds = new TreeSet<>();
			boolean textFound = false;

			for (Map.Entry<String, T> entry : localizedValues.entrySet()) {
				if (Validator.isNull(entry.getValue())) {
					continue;
				}

				textFound = true;

				if (availableLocalizedValues.containsKey(entry.getKey())) {
					keptLanguageIds.add(entry.getKey());
				}
			}

			if (!textFound) {
				return availableLocalizedValues;
			}

			skippedTextJSONObjects.add(
				JSONUtil.put(
					"fieldName", fieldName
				).put(
					"keptLanguageIds",
					JSONUtil.putAll(keptLanguageIds.toArray())
				).put(
					"sourceLanguageId", defaultLanguageId
				).put(
					"targetLanguageId", availableDefaultLanguageId
				));

			return availableLocalizedValues;
		}

		availableLocalizedValues.put(
			availableDefaultLanguageId, localizedValues.get(defaultLanguageId));

		copiedTextJSONObjects.add(
			JSONUtil.put(
				"fieldName", fieldName
			).put(
				"sourceLanguageId", defaultLanguageId
			).put(
				"targetLanguageId", availableDefaultLanguageId
			));

		return availableLocalizedValues;
	}

	private ServiceContext _getServiceContext(
		boolean approved, CMSMigrationContext cmsMigrationContext) {

		ServiceContext serviceContext = cmsMigrationContext.getServiceContext();

		serviceContext = (ServiceContext)serviceContext.clone();

		serviceContext.setAddGroupPermissions(true);
		serviceContext.setAddGuestPermissions(true);
		serviceContext.setUserId(cmsMigrationContext.getUserId());

		if (approved) {
			serviceContext.setWorkflowAction(WorkflowConstants.ACTION_PUBLISH);
		}
		else {
			serviceContext.setWorkflowAction(
				WorkflowConstants.ACTION_SAVE_DRAFT);
		}

		return serviceContext;
	}

	private boolean _isUnchangedAssetEntry(
		String className, long classPK, ObjectDefinition objectDefinition,
		ObjectEntry objectEntry) {

		AssetEntry sourceAssetEntry = _assetEntryLocalService.fetchEntry(
			className, classPK);

		if (sourceAssetEntry == null) {
			return true;
		}

		AssetEntry assetEntry = _assetEntryLocalService.fetchEntry(
			objectDefinition.getClassName(), objectEntry.getObjectEntryId());

		if ((assetEntry == null) ||
			(assetEntry.getPriority() != sourceAssetEntry.getPriority()) ||
			!Arrays.equals(
				ArrayUtil.sortedUnique(assetEntry.getCategoryIds()),
				ArrayUtil.sortedUnique(sourceAssetEntry.getCategoryIds())) ||
			!Arrays.equals(
				ArrayUtil.sortedUnique(assetEntry.getTagNames()),
				ArrayUtil.sortedUnique(sourceAssetEntry.getTagNames()))) {

			return false;
		}

		return true;
	}

	private void _putAvailableLocalizedValues(
		String availableDefaultLanguageId,
		List<JSONObject> copiedTextJSONObjects, String defaultLanguageId,
		List<JSONObject> droppedTextJSONObjects, String fieldNamePrefix,
		long groupId, List<JSONObject> skippedTextJSONObjects,
		Map<String, Serializable> values) {

		for (Map.Entry<String, Serializable> entry : values.entrySet()) {
			String key = entry.getKey();

			if (key.endsWith("_i18n") && (entry.getValue() instanceof Map)) {
				entry.setValue(
					(Serializable)_getAvailableLocalizedValues(
						availableDefaultLanguageId, copiedTextJSONObjects,
						defaultLanguageId, droppedTextJSONObjects,
						fieldNamePrefix + StringUtil.removeLast(key, "_i18n"),
						groupId, (Map<String, Serializable>)entry.getValue(),
						skippedTextJSONObjects));
			}
		}
	}

	private void _updateAssetEntryDates(
		ObjectDefinition objectDefinition, ObjectEntry objectEntry) {

		AssetEntry assetEntry = _assetEntryLocalService.fetchEntry(
			objectDefinition.getClassName(), objectEntry.getObjectEntryId());

		if (assetEntry == null) {
			return;
		}

		assetEntry.setCreateDate(objectEntry.getCreateDate());
		assetEntry.setModifiedDate(objectEntry.getModifiedDate());

		_assetEntryLocalService.updateAssetEntry(assetEntry);
	}

	private final AssetEntryLocalService _assetEntryLocalService;
	private final Language _language;
	private final ObjectEntryLocalService _objectEntryLocalService;
	private final ObjectFieldLocalService _objectFieldLocalService;
	private final ObjectFieldSettingLocalService
		_objectFieldSettingLocalService;
	private final Portal _portal;
	private final ResourcePermissionMigrator _resourcePermissionMigrator;
	private final UserLocalService _userLocalService;

}