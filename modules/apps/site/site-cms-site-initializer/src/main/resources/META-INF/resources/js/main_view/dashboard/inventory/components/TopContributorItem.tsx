/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

import ClaySticker from '@clayui/sticker';
import classNames from 'classnames';
import {sub} from 'frontend-js-web';
import React from 'react';

function getUserColorClassName(userId: number) {
	return `user-icon-color-${userId % 10}`;
}

function getUserNameInitials(userName: string) {
	const nameParts = userName.trim().split(/\s+/);

	return nameParts.length >= 2
		? `${nameParts[0].charAt(0)}${nameParts[1].charAt(0)}`.toUpperCase()
		: nameParts[0].charAt(0).toUpperCase();
}

export function TopContributorItem({
	assetsCount,
	maxAssetsCount,
	userId,
	userName,
}: {
	assetsCount: number;
	maxAssetsCount: number;
	userId: number;
	userName: string;
}) {
	const percentage = (assetsCount / maxAssetsCount) * 100;

	return (
		<div className="align-items-center d-flex flex-row w-100">
			<div className="align-items-center cms-dashboard__top-contributors__item-user d-flex">
				<ClaySticker
					className={classNames(
						'cms-dashboard__top-contributors__item-sticker flex-shrink-0 mr-2',
						getUserColorClassName(userId)
					)}
					shape="user-icon"
				>
					{getUserNameInitials(userName)}
				</ClaySticker>

				<div className="text-truncate">{userName}</div>
			</div>

			<div className="flex-grow-1 mx-3">
				<div
					aria-hidden="true"
					className="cms-dashboard__top-contributors__item-bar"
				>
					<div
						className="cms-dashboard__top-contributors__item-bar-fill"
						style={{width: `${percentage}%`}}
					/>
				</div>
			</div>

			<div className="cms-dashboard__top-contributors__item-count text-right">
				{sub(
					assetsCount === 1
						? Liferay.Language.get('x-asset')
						: Liferay.Language.get('x-assets'),
					[assetsCount]
				).toLowerCase()}
			</div>
		</div>
	);
}
