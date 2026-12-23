/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import React from 'react';

import {TopContributorItem} from '../../../../src/main/resources/META-INF/resources/js/main_view/dashboard/inventory/components/TopContributorItem';

const props = {
	assetsCount: 21,
	maxAssetsCount: 42,
	userId: 7,
	userName: 'Ana Silva',
};

describe('[CMS Dashboard] TopContributorItem', () => {
	it('renders the initials of the first and second names', () => {
		render(<TopContributorItem {...props} />);

		expect(screen.getByText('AS')).toBeInTheDocument();
	});

	it('sizes the bar relative to the top contributor', () => {
		const {container} = render(<TopContributorItem {...props} />);

		expect(
			container.querySelector(
				'.cms-dashboard__top-contributors__item-bar-fill'
			)
		).toHaveStyle({width: '50%'});
	});
});
