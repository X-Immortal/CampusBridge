from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.home_post_view import HomePostView
    from ..models.home_task_view import HomeTaskView


T = TypeVar("T", bound="HomeRecommendationsView")


@_attrs_define
class HomeRecommendationsView:
    """
    Attributes:
        hot_posts (list[HomePostView] | Unset):
        latest_tasks (list[HomeTaskView] | Unset):
    """

    hot_posts: list[HomePostView] | Unset = UNSET
    latest_tasks: list[HomeTaskView] | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        hot_posts: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.hot_posts, Unset):
            hot_posts = []
            for hot_posts_item_data in self.hot_posts:
                hot_posts_item = hot_posts_item_data.to_dict()
                hot_posts.append(hot_posts_item)

        latest_tasks: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.latest_tasks, Unset):
            latest_tasks = []
            for latest_tasks_item_data in self.latest_tasks:
                latest_tasks_item = latest_tasks_item_data.to_dict()
                latest_tasks.append(latest_tasks_item)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if hot_posts is not UNSET:
            field_dict["hotPosts"] = hot_posts
        if latest_tasks is not UNSET:
            field_dict["latestTasks"] = latest_tasks

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.home_post_view import HomePostView
        from ..models.home_task_view import HomeTaskView

        d = dict(src_dict)
        _hot_posts = d.pop("hotPosts", UNSET)
        hot_posts: list[HomePostView] | Unset = UNSET
        if _hot_posts is not UNSET:
            hot_posts = []
            for hot_posts_item_data in _hot_posts:
                hot_posts_item = HomePostView.from_dict(hot_posts_item_data)

                hot_posts.append(hot_posts_item)

        _latest_tasks = d.pop("latestTasks", UNSET)
        latest_tasks: list[HomeTaskView] | Unset = UNSET
        if _latest_tasks is not UNSET:
            latest_tasks = []
            for latest_tasks_item_data in _latest_tasks:
                latest_tasks_item = HomeTaskView.from_dict(latest_tasks_item_data)

                latest_tasks.append(latest_tasks_item)

        home_recommendations_view = cls(
            hot_posts=hot_posts,
            latest_tasks=latest_tasks,
        )

        home_recommendations_view.additional_properties = d
        return home_recommendations_view

    @property
    def additional_keys(self) -> list[str]:
        return list(self.additional_properties.keys())

    def __getitem__(self, key: str) -> Any:
        return self.additional_properties[key]

    def __setitem__(self, key: str, value: Any) -> None:
        self.additional_properties[key] = value

    def __delitem__(self, key: str) -> None:
        del self.additional_properties[key]

    def __contains__(self, key: str) -> bool:
        return key in self.additional_properties
