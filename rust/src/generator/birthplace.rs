use std::sync::LazyLock;

use serde::Deserialize;

use super::CardGenerationOptions;
use crate::{HkidSymbol, json_object::Object};

const CONFIG_DATA: &str = include_str!("../../../data/card-generation.json");
pub(super) static CARD_GENERATION: LazyLock<CardGenerationConfig> =
    LazyLock::new(|| load_config(CONFIG_DATA).expect("invalid bundled card-generation.json"));

pub(super) struct CardGenerationConfig {
    pub(super) default_options: CardGenerationOptions,
    birthplace_intervals: [(HkidSymbol, u32); 4],
}

impl CardGenerationConfig {
    pub(super) fn sample_birthplace(&self, rng: &mut fastrand::Rng) -> HkidSymbol {
        self.birthplace_for_ticket(rng.u32(..self.total_weight()))
    }

    fn total_weight(&self) -> u32 {
        self.birthplace_intervals.last().unwrap().1
    }

    fn birthplace_for_ticket(&self, ticket: u32) -> HkidSymbol {
        self.birthplace_intervals
            .iter()
            .find_map(|&(symbol, end)| (ticket < end).then_some(symbol))
            .expect("ticket must be within the total birthplace weight")
    }
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase", deny_unknown_fields)]
struct ConfigData {
    schema_version: i32,
    default_age_range: Object<AgeRange>,
    birthplace_weights: Object<BirthplaceWeights>,
}

#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
struct AgeRange {
    min: i32,
    max: i32,
}

#[derive(Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE", deny_unknown_fields)]
struct BirthplaceWeights {
    born_in_hong_kong: i32,
    born_in_mainland: i32,
    born_in_macao: i32,
    born_elsewhere: i32,
}

fn load_config(input: &str) -> Result<CardGenerationConfig, String> {
    let Object(data): Object<ConfigData> =
        serde_json::from_str(input).map_err(|error| error.to_string())?;
    if data.schema_version != 1 {
        return Err(format!(
            "unsupported schema version {}",
            data.schema_version
        ));
    }

    let AgeRange { min, max } = data.default_age_range.0;
    let default_options = CardGenerationOptions::new(min..=max, None)
        .map_err(|error| format!("invalid defaultAgeRange: {error}"))?;

    let weights = data.birthplace_weights;
    let mut birthplace_intervals = [
        (HkidSymbol::BornInHongKong, weights.born_in_hong_kong),
        (HkidSymbol::BornInMainland, weights.born_in_mainland),
        (HkidSymbol::BornInMacao, weights.born_in_macao),
        (HkidSymbol::BornElsewhere, weights.born_elsewhere),
    ];
    let mut total = 0i32;
    for (symbol, weight) in &mut birthplace_intervals {
        if *weight < 0 {
            return Err(format!("negative birthplace weight for {symbol:?}"));
        }
        total = total
            .checked_add(*weight)
            .ok_or("total birthplace weight exceeds 2147483647")?;
        *weight = total;
    }
    if total == 0 {
        return Err("total birthplace weight must be positive".into());
    }

    Ok(CardGenerationConfig {
        default_options,
        birthplace_intervals: birthplace_intervals.map(|(symbol, end)| (symbol, end as u32)),
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{HkidGenerator, NaiveDate};

    const CUSTOM_CONFIG: &str = r#"{
        "schemaVersion": 1,
        "defaultAgeRange": {"min": 90, "max": 90},
        "birthplaceWeights": {
            "BORN_IN_HONG_KONG": 0,
            "BORN_IN_MAINLAND": 0,
            "BORN_IN_MACAO": 1,
            "BORN_ELSEWHERE": 0
        }
    }"#;

    #[test]
    fn census_tickets_match_the_2021_birthplace_counts() {
        assert_eq!(CARD_GENERATION.total_weight(), 7_413_070);
        for (first, last, birthplace) in [
            (0, 4_574_833, HkidSymbol::BornInHongKong),
            (4_574_834, 6_718_959, HkidSymbol::BornInMainland),
            (6_718_960, 6_770_934, HkidSymbol::BornInMacao),
            (6_770_935, 7_413_069, HkidSymbol::BornElsewhere),
        ] {
            assert_eq!(CARD_GENERATION.birthplace_for_ticket(first), birthplace);
            assert_eq!(CARD_GENERATION.birthplace_for_ticket(last), birthplace);
        }
    }

    #[test]
    fn custom_config_sets_age_options_and_samples_the_nonzero_birthplace() {
        let config = load_config(CUSTOM_CONFIG).unwrap();
        assert_eq!(config.total_weight(), 1);
        assert_eq!(
            config.sample_birthplace(&mut fastrand::Rng::new()),
            HkidSymbol::BornInMacao
        );

        let reference = NaiveDate::from_ymd_opt(2026, 7, 27).unwrap();
        let card = HkidGenerator::new()
            .card_with_options(reference, None, config.default_options)
            .unwrap();
        assert_eq!(card.age_on(reference).unwrap(), Some(90));
    }

    #[test]
    fn config_rejects_duplicate_fields_trailing_data_and_negative_zero() {
        for (input, expected) in [
            (
                CUSTOM_CONFIG.replace("\"min\": 90", "\"min\": 0, \"min\": 90"),
                "duplicate field",
            ),
            (format!("{CUSTOM_CONFIG} trailing"), "trailing characters"),
            (
                CUSTOM_CONFIG.replace("\"BORN_IN_HONG_KONG\": 0", "\"BORN_IN_HONG_KONG\": -0"),
                "expected i32",
            ),
        ] {
            let error = load_config(&input).err().unwrap();
            assert!(error.contains(expected), "{error}");
        }
    }

    #[test]
    fn config_accepts_age_and_weight_sum_boundaries() {
        let max_weights = format!(
            r#"{{
                "schemaVersion": 1,
                "defaultAgeRange": {{"min": 11, "max": 100}},
                "birthplaceWeights": {{
                    "BORN_IN_HONG_KONG": {},
                    "BORN_IN_MAINLAND": 0,
                    "BORN_IN_MACAO": 0,
                    "BORN_ELSEWHERE": 1
                }}
            }}"#,
            i32::MAX - 1
        );
        let config = load_config(&max_weights).unwrap();
        assert_eq!(config.default_options.ages(), 11..=100);
        assert_eq!(config.total_weight(), i32::MAX as u32);
        assert_eq!(
            config.birthplace_for_ticket((i32::MAX - 2) as u32),
            HkidSymbol::BornInHongKong
        );
        assert_eq!(
            config.birthplace_for_ticket((i32::MAX - 1) as u32),
            HkidSymbol::BornElsewhere
        );
    }

    #[test]
    fn config_rejects_invalid_schema_shapes_ages_and_weights() {
        use serde_json::{Value, json};

        let original: Value = serde_json::from_str(CONFIG_DATA).unwrap();
        let assert_rejected = |mutate: &dyn Fn(&mut Value)| {
            let mut data = original.clone();
            mutate(&mut data);
            assert!(load_config(&data.to_string()).is_err());
        };

        for version in [json!(0), json!(2), json!(1.5), json!("1"), Value::Null] {
            assert_rejected(&|data| data["schemaVersion"] = version.clone());
        }
        assert_rejected(&|data| data["extra"] = json!(true));
        assert_rejected(&|data| {
            data.as_object_mut().unwrap().remove("defaultAgeRange");
        });
        assert_rejected(&|data| {
            *data = json!([
                data["schemaVersion"],
                data["defaultAgeRange"],
                data["birthplaceWeights"]
            ]);
        });
        assert_rejected(&|data| data["defaultAgeRange"] = json!([11, 85]));
        assert_rejected(&|data| data["defaultAgeRange"]["step"] = json!(1));
        assert_rejected(&|data| data["birthplaceWeights"] = json!([1, 1, 1, 1]));
        assert_rejected(&|data| {
            data["birthplaceWeights"]
                .as_object_mut()
                .unwrap()
                .remove("BORN_ELSEWHERE");
        });
        assert_rejected(&|data| data["birthplaceWeights"]["RIGHT_OF_ABODE"] = json!(1));

        for (min, max) in [(10, 85), (11, 101), (50, 40)] {
            assert_rejected(&|data| {
                data["defaultAgeRange"] = json!({"min": min, "max": max});
            });
        }

        assert_rejected(&|data| data["birthplaceWeights"]["BORN_IN_MACAO"] = json!(-1));
        assert_rejected(&|data| {
            data["birthplaceWeights"] = json!({
                "BORN_IN_HONG_KONG": 0,
                "BORN_IN_MAINLAND": 0,
                "BORN_IN_MACAO": 0,
                "BORN_ELSEWHERE": 0,
            });
        });
        assert_rejected(&|data| {
            data["birthplaceWeights"] = json!({
                "BORN_IN_HONG_KONG": i32::MAX,
                "BORN_IN_MAINLAND": 1,
                "BORN_IN_MACAO": 0,
                "BORN_ELSEWHERE": 0,
            });
        });
    }
}
