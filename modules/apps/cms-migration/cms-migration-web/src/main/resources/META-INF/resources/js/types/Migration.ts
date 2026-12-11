/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import {LabelDisplayType} from '@clayui/label';

export interface IChangedDefaultLanguage {
	sourceLanguageId: string;
	targetLanguageId: string;
}

export interface ICopiedText {
	fieldName: string;
	sourceLanguageId: string;
	targetLanguageId: string;
}

export interface IDroppedText {
	fieldName: string;
	languageId: string;
}

export interface IMigration {
	backgroundTaskId: number;
	completed: boolean;
	counts: {label: string; value: number}[];
	createDate: string;
	errors: string[];
	inProgress: boolean;
	itemTitle?: string;
	name: string;
	openLogsURL?: string;
	phaseLabel?: string;
	progress: number;
	reviewItems?: IReviewItems;
	statusDisplayType: LabelDisplayType;
	statusLabel: string;
	successful: boolean;
	targetSpaceName?: string;
	urlMappings?: IURLMappings;
	warnings: string[];
}

export interface IReviewItem {
	changedDefaultLanguage?: IChangedDefaultLanguage;
	copiedTexts: ICopiedText[];
	droppedTexts: IDroppedText[];
	editURL: string;
	skippedTexts: ISkippedText[];
	title: string;
}

export interface IReviewItems {
	count: number;
	itemsURL: string;
}

export interface ISkippedText {
	fieldName: string;
	keptLanguageIds?: string[];
	sourceLanguageId: string;
	targetLanguageId: string;
}

export interface IURLMapping {
	actionRequired: boolean;
	newURL: string;
	oldURL: string;
	statusLabel: string;
	type: string;
}

export interface IURLMappings {
	actionRequiredCount: number;
	count: number;
	exportURL: string;
	itemsURL: string;
}
