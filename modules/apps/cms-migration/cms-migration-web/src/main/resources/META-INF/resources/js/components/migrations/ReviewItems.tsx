/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import ClayLoadingIndicator from '@clayui/loading-indicator';
import {ClayPaginationBarWithBasicItems} from '@clayui/pagination-bar';
import ClayPanel from '@clayui/panel';
import {useSessionState} from 'frontend-js-components-web';
import {createResourceURL, fetch, sub} from 'frontend-js-web';
import React, {useEffect, useState} from 'react';

import {IReviewItem, IReviewItems} from '../../types/Migration';

const PAGE_SIZES = [{label: 20}, {label: 50}, {label: 100}];

export default function ReviewItems({
	numberFormat,
	reviewItems: {count, itemsURL},
	sessionKey,
}: {
	numberFormat: Intl.NumberFormat;
	reviewItems: IReviewItems;
	sessionKey: string;
}) {
	const [error, setError] = useState(false);
	const [expanded, setExpanded] = useSessionState<boolean>(sessionKey);
	const [items, setItems] = useState<IReviewItem[] | null>(null);
	const [page, setPage] = useState(1);
	const [pageSize, setPageSize] = useState(PAGE_SIZES[0].label);

	useEffect(() => {
		if (!expanded) {
			return;
		}

		const abortController = new AbortController();

		setError(false);
		setItems(null);

		fetch(createResourceURL(itemsURL, {page, pageSize}).toString(), {
			signal: abortController.signal,
		})
			.then((response: Response) => response.json())
			.then((json: {items: IReviewItem[]}) => {
				if (!abortController.signal.aborted) {
					setItems(json.items);
				}
			})
			.catch(() => {
				if (!abortController.signal.aborted) {
					setError(true);
				}
			});

		return () => abortController.abort();
	}, [expanded, itemsURL, page, pageSize]);

	return (
		<ClayPanel
			collapsable
			displayTitle={
				<ClayPanel.Title className="text-info">
					{sub(
						Liferay.Language.get(
							'cms-migration-x-entries-to-review'
						),
						numberFormat.format(count)
					)}
				</ClayPanel.Title>
			}
			displayType="unstyled"
			expanded={!!expanded}
			onExpandedChange={setExpanded}
			showCollapseIcon
			style={
				{
					'--panel-header-collapse-icon-right': '0',
				} as React.CSSProperties
			}
		>
			<ClayPanel.Body>
				{error && (
					<div className="text-danger">
						{Liferay.Language.get('an-unexpected-error-occurred')}
					</div>
				)}

				{!error && !items && <ClayLoadingIndicator />}

				{!error && items && (
					<ul>
						{items.map(
							({
								changedDefaultLanguage,
								copiedTexts,
								droppedTexts,
								editURL,
								skippedTexts,
								title,
							}) => (
								<li key={editURL}>
									<a
										href={editURL}
										rel="noopener noreferrer"
										target="_blank"
									>
										{title}
									</a>

									<ul>
										{changedDefaultLanguage && (
											<li>
												{sub(
													Liferay.Language.get(
														'cms-migration-the-default-language-of-the-entry-was-changed-from-x-to-x'
													),
													changedDefaultLanguage.sourceLanguageId,
													changedDefaultLanguage.targetLanguageId
												)}
											</li>
										)}

										{copiedTexts.map(
											({
												fieldName,
												sourceLanguageId,
												targetLanguageId,
											}) => (
												<li key={fieldName}>
													{sub(
														Liferay.Language.get(
															'cms-migration-x-had-no-text-in-x-the-default-language-of-the-entry-which-cannot-be-empty-so-the-x-text-was-copied-to-it'
														),
														fieldName,
														targetLanguageId,
														sourceLanguageId
													)}
												</li>
											)
										)}

										{droppedTexts.map(
											({fieldName, languageId}) => (
												<li
													key={`${fieldName}-${languageId}`}
												>
													{sub(
														Liferay.Language.get(
															'cms-migration-x-had-text-in-x-which-the-space-does-not-support-so-it-was-not-migrated'
														),
														fieldName,
														languageId
													)}
												</li>
											)
										)}

										{skippedTexts.map(
											({
												fieldName,
												keptLanguageIds,
												sourceLanguageId,
												targetLanguageId,
											}) => (
												<li key={fieldName}>
													{keptLanguageIds?.length
														? sub(
																Liferay.Language.get(
																	'cms-migration-x-had-no-text-in-x-the-default-language-of-the-entry-so-it-was-left-empty-its-x-text-was-kept'
																),
																fieldName,
																targetLanguageId,
																keptLanguageIds.join(
																	', '
																)
															)
														: sub(
																Liferay.Language.get(
																	'cms-migration-x-had-no-text-in-x-the-default-language-of-the-source-content-or-in-the-languages-of-the-space-so-it-was-left-empty'
																),
																fieldName,
																sourceLanguageId
															)}
												</li>
											)
										)}
									</ul>
								</li>
							)
						)}
					</ul>
				)}

				{count > PAGE_SIZES[0].label && (
					<ClayPaginationBarWithBasicItems
						active={page}
						activeDelta={pageSize}
						deltas={PAGE_SIZES}
						ellipsisBuffer={1}
						labels={{
							paginationResults: Liferay.Language.get(
								'showing-x-to-x-of-x-entries'
							),
							perPageItems: Liferay.Language.get('x-items'),
							selectPerPageItems: Liferay.Language.get('x-items'),
						}}
						onActiveChange={setPage}
						onDeltaChange={(delta: number) => {
							setPage(1);
							setPageSize(delta);
						}}
						totalItems={count}
					/>
				)}
			</ClayPanel.Body>
		</ClayPanel>
	);
}
