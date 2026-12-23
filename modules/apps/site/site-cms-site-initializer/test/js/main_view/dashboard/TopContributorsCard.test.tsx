/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import '@testing-library/jest-dom';
import {
	fireEvent,
	render,
	screen,
	waitFor,
	waitForElementToBeRemoved,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import React from 'react';

import ApiHelper from '../../../../src/main/resources/META-INF/resources/js/common/services/ApiHelper';
import {
	InventoryContextProvider,
	initialLanguage,
} from '../../../../src/main/resources/META-INF/resources/js/main_view/dashboard/inventory/InventoryContext';
import {TopContributorsCard} from '../../../../src/main/resources/META-INF/resources/js/main_view/dashboard/inventory/components/TopContributorsCard';

const topContributors = [
	{assetCount: 42, userId: 1, userName: 'Ana Silva'},
	{assetCount: 31, userId: 2, userName: 'John Doe'},
];

describe('[CMS Dashboard] TopContributorsCard', () => {
	afterEach(() => {
		jest.restoreAllMocks();
	});

	it('renders the contributors', async () => {
		jest.spyOn(ApiHelper, 'get').mockResolvedValue({
			data: {
				items: topContributors,
				lastPage: 1,
				page: 1,
				pageSize: 5,
				totalCount: 2,
			},
			error: null,
		});

		render(<TopContributorsCard />);

		await waitForElementToBeRemoved(() => screen.getByTestId('loading'));

		expect(screen.getByText('Ana Silva')).toBeInTheDocument();
		expect(screen.getByText('John Doe')).toBeInTheDocument();
		expect(
			screen.queryByText('no-contributors-yet')
		).not.toBeInTheDocument();
	});

	it('renders the empty state when there are no contributors', async () => {
		jest.spyOn(ApiHelper, 'get').mockResolvedValue({
			data: {items: [], lastPage: 1, page: 1, pageSize: 5, totalCount: 0},
			error: null,
		});

		render(<TopContributorsCard />);

		await waitForElementToBeRemoved(() => screen.getByTestId('loading'));

		expect(
			screen.getByText(
				'no-assets-were-created-in-the-selected-spaces-for-this-period'
			)
		).toBeInTheDocument();
		expect(screen.getByText('no-contributors-yet')).toBeInTheDocument();
	});

	it('requests the last 30 days by default', async () => {
		const getSpy = jest.spyOn(ApiHelper, 'get').mockResolvedValue({
			data: {items: [], lastPage: 1, page: 1, pageSize: 5, totalCount: 0},
			error: null,
		});

		render(<TopContributorsCard />);

		await waitForElementToBeRemoved(() => screen.getByTestId('loading'));

		expect(getSpy).toHaveBeenCalledWith(
			'/o/analytics-cms-rest/v1.0/top-contributors?pageSize=5&rangeKey=30'
		);
	});

	it.each([
		['last-24-hours', '0'],
		['last-7-days', '7'],
		['last-28-days', '28'],
		['last-90-days', '90'],
	])(
		'requests the contributors again when "%s" is selected',
		async (label, rangeKey) => {
			const getSpy = jest
				.spyOn(ApiHelper, 'get')
				.mockResolvedValueOnce({
					data: {
						items: [topContributors[0]],
						lastPage: 1,
						page: 1,
						pageSize: 5,
						totalCount: 1,
					},
					error: null,
				})
				.mockResolvedValueOnce({
					data: {
						items: [topContributors[1]],
						lastPage: 1,
						page: 1,
						pageSize: 5,
						totalCount: 1,
					},
					error: null,
				});

			render(<TopContributorsCard />);

			expect(await screen.findByText('Ana Silva')).toBeInTheDocument();

			await userEvent.click(
				screen.getByRole('button', {name: /last-30-days/})
			);

			await userEvent.click(
				screen.getByRole('menuitem', {name: new RegExp(label)})
			);

			expect(await screen.findByText('John Doe')).toBeInTheDocument();
			expect(screen.queryByText('Ana Silva')).not.toBeInTheDocument();

			expect(getSpy).toHaveBeenLastCalledWith(
				`/o/analytics-cms-rest/v1.0/top-contributors?pageSize=5&rangeKey=${rangeKey}`
			);
		}
	);

	it('requests the contributors of a custom range', async () => {
		const getSpy = jest.spyOn(ApiHelper, 'get').mockResolvedValue({
			data: {items: [], lastPage: 1, page: 1, pageSize: 5, totalCount: 0},
			error: null,
		});

		render(<TopContributorsCard />);

		await waitForElementToBeRemoved(() => screen.getByTestId('loading'));

		await userEvent.click(
			screen.getByRole('button', {name: /last-30-days/})
		);

		await userEvent.click(
			screen.getByRole('menuitem', {name: /custom-range/})
		);

		const rangeStartInput = (
			await screen.findByTestId('range-start')
		).querySelector('input.form-control');
		const rangeEndInput = (
			await screen.findByTestId('range-end')
		).querySelector('input.form-control');

		fireEvent.change(rangeStartInput as HTMLInputElement, {
			target: {value: '2025-05-10'},
		});
		fireEvent.change(rangeEndInput as HTMLInputElement, {
			target: {value: '2025-05-20'},
		});

		await userEvent.click(screen.getByRole('button', {name: 'add-filter'}));

		await waitFor(() =>
			expect(getSpy).toHaveBeenLastCalledWith(
				'/o/analytics-cms-rest/v1.0/top-contributors?pageSize=5&rangeEnd=2025-05-20&rangeStart=2025-05-10'
			)
		);

		expect(
			await screen.findByText('no-contributors-yet')
		).toBeInTheDocument();
	});

	it('requests the contributors of the selected space', async () => {
		const getSpy = jest.spyOn(ApiHelper, 'get').mockResolvedValue({
			data: {
				items: topContributors,
				lastPage: 1,
				page: 1,
				pageSize: 5,
				totalCount: 2,
			},
			error: null,
		});

		render(
			<InventoryContextProvider
				value={{
					filters: {
						language: initialLanguage,
						space: {label: 'Marketing', value: '38491'},
					},
				}}
			>
				<TopContributorsCard />
			</InventoryContextProvider>
		);

		await waitForElementToBeRemoved(() => screen.getByTestId('loading'));

		expect(getSpy).toHaveBeenCalledWith(
			'/o/analytics-cms-rest/v1.0/top-contributors?depotEntryId=38491&pageSize=5&rangeKey=30'
		);
	});

	it('removes the previous contributors when the request fails', async () => {
		jest.spyOn(console, 'error').mockImplementation(() => {});
		jest.spyOn(ApiHelper, 'get')
			.mockResolvedValueOnce({
				data: {
					items: topContributors,
					lastPage: 1,
					page: 1,
					pageSize: 5,
					totalCount: 2,
				},
				error: null,
			})
			.mockResolvedValueOnce({
				data: null,
				error: 'Internal Server Error',
			});

		render(<TopContributorsCard />);

		expect(await screen.findByText('Ana Silva')).toBeInTheDocument();

		await userEvent.click(
			screen.getByRole('button', {name: /last-30-days/})
		);

		await userEvent.click(
			screen.getByRole('menuitem', {name: /last-7-days/})
		);

		expect(
			await screen.findByText('no-contributors-yet')
		).toBeInTheDocument();
		expect(screen.queryByText('Ana Silva')).not.toBeInTheDocument();
	});
});
