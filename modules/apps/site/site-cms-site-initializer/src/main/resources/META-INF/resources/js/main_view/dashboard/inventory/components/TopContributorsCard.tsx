/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import {Body, Cell, Row, Table} from '@clayui/core';
import ClayEmptyState from '@clayui/empty-state';
import ClayLoadingIndicator from '@clayui/loading-indicator';
import {
	RangeSelector,
	RangeSelectors,
	RangeSelectorsDropdown,
	buildQueryString,
	getSafeRangeSelector,
} from '@liferay/analytics-reports-js-components-web';
import React, {useContext, useEffect, useState} from 'react';

import ApiHelper from '../../../../common/services/ApiHelper';
import {BaseCard} from '../../common/BaseCard';
import {InventoryContext} from '../InventoryContext';
import {TopContributorItem} from './TopContributorItem';

const PAGE_SIZE = 5;

type TopContributor = {
	assetCount: number;
	userId: number;
	userName: string;
};

type TopContributorsPage = {
	items: TopContributor[];
	lastPage: number;
	page: number;
	pageSize: number;
	totalCount: number;
};

export function TopContributorsCard() {
	const {
		filters: {space},
	} = useContext(InventoryContext);

	const [loading, setLoading] = useState(true);
	const [rangeSelector, setRangeSelector] = useState<RangeSelector>({
		rangeEnd: '',
		rangeKey: RangeSelectors.Last30Days,
		rangeStart: '',
	});
	const [topContributors, setTopContributors] = useState<TopContributor[]>(
		[]
	);

	const queryParams = buildQueryString(
		{
			depotEntryId: space.value,
			pageSize: String(PAGE_SIZE),
			...getSafeRangeSelector(rangeSelector),
		},
		{
			shouldIgnoreParam: (value) => value === 'all',
		}
	);

	useEffect(() => {
		async function fetchData() {
			setLoading(true);

			const {data, error} = await ApiHelper.get<TopContributorsPage>(
				`/o/analytics-cms-rest/v1.0/top-contributors${queryParams}`
			);

			if (data) {
				setTopContributors(data.items);
			}

			if (error) {
				console.error(error);

				setTopContributors([]);
			}

			setLoading(false);
		}

		fetchData();
	}, [queryParams]);

	return (
		<BaseCard
			Preferences={
				<>
					<RangeSelectorsDropdown
						activeRangeSelector={rangeSelector}
						availableRangeKeys={[
							RangeSelectors.Last24Hours,
							RangeSelectors.Last7Days,
							RangeSelectors.Last28Days,
							RangeSelectors.Last30Days,
							RangeSelectors.Last90Days,
							RangeSelectors.CustomRange,
						]}
						onChange={setRangeSelector}
					/>
				</>
			}
			ariaLevel={3}
			description={Liferay.Language.get(
				'these-are-the-people-who-created-the-most-assets-in-the-selected-spaces'
			)}
			role="heading"
			title={Liferay.Language.get('top-contributors')}
		>
			{loading ? (
				<ClayLoadingIndicator
					data-testid="loading"
					displayType="primary"
					shape="squares"
					size="md"
				/>
			) : !topContributors.length ? (
				<ClayEmptyState
					className="cms-dashboard__empty-state"
					description={Liferay.Language.get(
						'no-assets-were-created-in-the-selected-spaces-for-this-period'
					)}
					imgSrc={`${Liferay.ThemeDisplay.getPathThemeImages()}/states/cms_empty_state.svg`}
					imgSrcReducedMotion={`${Liferay.ThemeDisplay.getPathThemeImages()}/states/cms_empty_state.svg`}
					title={Liferay.Language.get('no-contributors-yet')}
				/>
			) : (
				<Table
					borderless
					className="cms-dashboard__top-contributors__table"
					hover={false}
					responsive={false}
					striped={false}
				>
					<Body items={topContributors}>
						{(row) => (
							<Row>
								<Cell>
									<TopContributorItem
										assetsCount={row.assetCount}
										maxAssetsCount={
											topContributors[0].assetCount
										}
										userId={row.userId}
										userName={row.userName}
									/>
								</Cell>
							</Row>
						)}
					</Body>
				</Table>
			)}
		</BaseCard>
	);
}
