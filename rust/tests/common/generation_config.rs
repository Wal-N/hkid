use std::ops::RangeInclusive;

use serde::Deserialize;

pub(crate) fn bundled_default_ages() -> RangeInclusive<i32> {
    let config: serde_json::Value =
        serde_json::from_str(include_str!("../../../data/card-generation.json")).unwrap();
    let age_range = &config["defaultAgeRange"];
    let min = i32::deserialize(&age_range["min"]).unwrap();
    let max = i32::deserialize(&age_range["max"]).unwrap();
    min..=max
}
