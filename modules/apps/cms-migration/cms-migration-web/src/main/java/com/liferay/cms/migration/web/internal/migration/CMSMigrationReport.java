/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.cms.migration.web.internal.migration;

import com.liferay.portal.kernel.backgroundtask.BackgroundTask;
import com.liferay.portal.kernel.json.JSONArray;
import com.liferay.portal.kernel.json.JSONFactoryUtil;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.util.ListUtil;
import com.liferay.portal.kernel.util.Validator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * @author Lino Alves
 */
public class CMSMigrationReport {

	/**
	 * Returns the report that a migration stored as the status message of its
	 * background task. A status message that is not a report becomes the only
	 * error of the returned report.
	 */
	public static CMSMigrationReport of(BackgroundTask backgroundTask) {
		String statusMessage = backgroundTask.getStatusMessage();

		if (Validator.isNull(statusMessage)) {
			return new CMSMigrationReport();
		}

		try {
			return of(JSONFactoryUtil.createJSONObject(statusMessage));
		}
		catch (Exception exception) {
			if (_log.isDebugEnabled()) {
				_log.debug(exception);
			}

			CMSMigrationReport cmsMigrationReport = new CMSMigrationReport();

			cmsMigrationReport.addError(statusMessage);

			return cmsMigrationReport;
		}
	}

	public static CMSMigrationReport of(JSONObject jsonObject) {
		CMSMigrationReport cmsMigrationReport = new CMSMigrationReport();

		if (jsonObject == null) {
			return cmsMigrationReport;
		}

		JSONObject countsJSONObject = jsonObject.getJSONObject("counts");

		if (countsJSONObject != null) {
			for (String key : countsJSONObject.keySet()) {
				cmsMigrationReport._counts.put(
					key, countsJSONObject.getLong(key));
			}
		}

		JSONArray errorsJSONArray = jsonObject.getJSONArray("errors");

		if (errorsJSONArray != null) {
			for (int i = 0; i < errorsJSONArray.length(); i++) {
				cmsMigrationReport._errors.add(errorsJSONArray.getString(i));
			}
		}

		JSONObject reviewItemsJSONObject = jsonObject.getJSONObject(
			"reviewItems");

		if (reviewItemsJSONObject != null) {
			cmsMigrationReport._reviewItemsCount =
				reviewItemsJSONObject.getLong("count");
		}

		JSONObject urlMappingsJSONObject = jsonObject.getJSONObject(
			"urlMappings");

		if (urlMappingsJSONObject != null) {
			cmsMigrationReport._urlMappingsActionRequiredCount =
				urlMappingsJSONObject.getLong("actionRequiredCount");
			cmsMigrationReport._urlMappingsCount =
				urlMappingsJSONObject.getLong("count");
		}

		JSONArray warningsJSONArray = jsonObject.getJSONArray("warnings");

		if (warningsJSONArray != null) {
			for (int i = 0; i < warningsJSONArray.length(); i++) {
				cmsMigrationReport._warnings.add(
					warningsJSONArray.getString(i));
			}
		}

		return cmsMigrationReport;
	}

	public synchronized void addCMSMigrationURLMapping(
		CMSMigrationURLMapping cmsMigrationURLMapping) {

		_cmsMigrationURLMappings.add(cmsMigrationURLMapping);

		if (cmsMigrationURLMapping.isActionRequired()) {
			_urlMappingsActionRequiredCount++;
		}

		_urlMappingsCount++;
	}

	public synchronized void addChangedDefaultLanguage(
		long objectEntryId, String sourceLanguageId, String targetLanguageId,
		String title) {

		JSONObject reviewItemJSONObject = _getReviewItemJSONObject(
			objectEntryId, title);

		reviewItemJSONObject.put(
			"changedDefaultLanguage",
			JSONUtil.put(
				"sourceLanguageId", sourceLanguageId
			).put(
				"targetLanguageId", targetLanguageId
			));
	}

	public synchronized void addCopiedTexts(
		List<JSONObject> copiedTextJSONObjects, long objectEntryId,
		String title) {

		_addTexts(copiedTextJSONObjects, "copiedTexts", objectEntryId, title);
	}

	public synchronized void addDroppedTexts(
		List<JSONObject> droppedTextJSONObjects, long objectEntryId,
		String title) {

		_addTexts(droppedTextJSONObjects, "droppedTexts", objectEntryId, title);
	}

	public synchronized void addError(String error) {
		_errors.add(error);
	}

	public synchronized void addSkippedTexts(
		List<JSONObject> skippedTextJSONObjects, long objectEntryId,
		String title) {

		_addTexts(skippedTextJSONObjects, "skippedTexts", objectEntryId, title);
	}

	public synchronized void addWarning(String warning) {
		_warnings.add(warning);
	}

	/**
	 * Returns the URL mappings that the migration added to this report, with
	 * the ones that require action first. A report read from a background
	 * task has none, because the URL mappings are stored as an attachment of
	 * the background task.
	 *
	 * @see CMSMigrationURLMappingsAttachment
	 */
	public List<CMSMigrationURLMapping> getCMSMigrationURLMappings() {
		return ListUtil.sort(
			_cmsMigrationURLMappings,
			Comparator.comparing(
				CMSMigrationURLMapping::isActionRequired
			).reversed(
			).thenComparing(
				CMSMigrationURLMapping::getStatus
			));
	}

	public Map<String, Long> getCounts() {
		return _counts;
	}

	public List<String> getErrors() {
		return _errors;
	}

	/**
	 * Returns the entries to review that the migration added to this report.
	 * A report read from a background task has none, because the entries to
	 * review are stored as an attachment of the background task.
	 *
	 * @see CMSMigrationReviewItemsAttachment
	 */
	public Collection<JSONObject> getReviewItemJSONObjects() {
		return _reviewItemJSONObjects.values();
	}

	public long getReviewItemsCount() {
		return _reviewItemsCount;
	}

	public long getURLMappingsActionRequiredCount() {
		return _urlMappingsActionRequiredCount;
	}

	public long getURLMappingsCount() {
		return _urlMappingsCount;
	}

	public List<String> getWarnings() {
		return _warnings;
	}

	public boolean hasErrors() {
		return !_errors.isEmpty();
	}

	public boolean hasReviewItems() {
		if (_reviewItemsCount > 0) {
			return true;
		}

		return false;
	}

	public boolean hasWarnings() {
		return !_warnings.isEmpty();
	}

	public synchronized void increment(String key) {
		_counts.merge(key, 1L, Long::sum);
	}

	public JSONObject toJSONObject() {
		JSONObject countsJSONObject = JSONFactoryUtil.createJSONObject();

		for (Map.Entry<String, Long> entry : _counts.entrySet()) {
			countsJSONObject.put(entry.getKey(), entry.getValue());
		}

		return JSONUtil.put(
			"counts", countsJSONObject
		).put(
			"errors", JSONUtil.putAll(_errors.toArray())
		).put(
			"reviewItems", JSONUtil.put("count", _reviewItemsCount)
		).put(
			"urlMappings",
			JSONUtil.put(
				"actionRequiredCount", _urlMappingsActionRequiredCount
			).put(
				"count", _urlMappingsCount
			)
		).put(
			"warnings", JSONUtil.putAll(_warnings.toArray())
		);
	}

	private void _addTexts(
		List<JSONObject> jsonObjects, String key, long objectEntryId,
		String title) {

		if (ListUtil.isEmpty(jsonObjects)) {
			return;
		}

		JSONObject reviewItemJSONObject = _getReviewItemJSONObject(
			objectEntryId, title);

		reviewItemJSONObject.put(
			key,
			JSONUtil.concat(
				reviewItemJSONObject.getJSONArray(key),
				JSONUtil.putAll(jsonObjects.toArray())));
	}

	private JSONObject _getReviewItemJSONObject(
		long objectEntryId, String title) {

		return _reviewItemJSONObjects.computeIfAbsent(
			objectEntryId,
			key -> {
				_reviewItemsCount++;

				return JSONUtil.put(
					"copiedTexts", JSONUtil.putAll()
				).put(
					"droppedTexts", JSONUtil.putAll()
				).put(
					"skippedTexts", JSONUtil.putAll()
				);
			}
		).put(
			"objectEntryId", objectEntryId
		).put(
			"title", title
		);
	}

	private static final Log _log = LogFactoryUtil.getLog(
		CMSMigrationReport.class);

	private final List<CMSMigrationURLMapping> _cmsMigrationURLMappings =
		new ArrayList<>();
	private final Map<String, Long> _counts = new TreeMap<>();
	private final List<String> _errors = new ArrayList<>();
	private final Map<Long, JSONObject> _reviewItemJSONObjects =
		new LinkedHashMap<>();
	private long _reviewItemsCount;
	private long _urlMappingsActionRequiredCount;
	private long _urlMappingsCount;
	private final List<String> _warnings = new ArrayList<>();

}