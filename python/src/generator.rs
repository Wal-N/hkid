use hkid_core::{CardGenerationOptions, GenerationError, HkidGenerator, NaiveDate};
use pyo3::prelude::*;
use pyo3::types::PyEllipsis;

use crate::card::{Card, SexInput};
use crate::name::GeneratedName;
use crate::number::{Number, Prefix};
use crate::symbols::SymbolInput;
use crate::value_error;

/// Generate sample numbers, names, dates and complete HKID cards.
#[pyclass(name = "HkidGenerator", module = "hkid_utils")]
pub(crate) struct Generator(HkidGenerator);

#[derive(Default)]
struct AgeBound(Option<i32>);

impl<'py> FromPyObject<'_, 'py> for AgeBound {
    type Error = PyErr;

    fn extract(value: Borrowed<'_, 'py, PyAny>) -> PyResult<Self> {
        // PyO3 displays nonliteral defaults as Ellipsis in the Python signature.
        if value.is_instance_of::<PyEllipsis>() {
            return Ok(Self::default());
        }
        value.extract().map(|age| Self(Some(age)))
    }
}

#[pymethods]
impl Generator {
    #[new]
    fn new() -> Self {
        Self(HkidGenerator::new())
    }

    /// Generate a number using a defined prefix.
    fn number(&mut self) -> Number {
        Number(self.0.number())
    }

    /// Generate a number with any one- or two-letter prefix.
    fn number_with_any_prefix(&mut self) -> Number {
        Number(self.0.number_with_any_prefix())
    }

    /// Choose a prefix from a nonempty sequence of DefinedPrefix values.
    fn number_from_prefixes(&mut self, prefixes: Vec<Prefix>) -> PyResult<Number> {
        let allowed: Vec<_> = prefixes.into_iter().map(|prefix| prefix.0).collect();
        self.0
            .number_from_prefixes(&allowed)
            .map(Number)
            .map_err(value_error)
    }

    /// Sample a date from start (inclusive) to end (exclusive). The default end is today.
    #[pyo3(signature = (start, end=None))]
    fn date_in_range(
        &mut self,
        py: Python<'_>,
        start: NaiveDate,
        end: Option<NaiveDate>,
    ) -> PyResult<NaiveDate> {
        let end = match end {
            Some(end) => end,
            None => crate::today(py)?,
        };
        self.0.date_in_range(start, Some(end)).map_err(value_error)
    }

    /// Generate a Chinese name with commercial codes and matching Cantonese romanisation.
    #[pyo3(signature = (*, sex=None, personal_name_length=None))]
    fn name(
        &mut self,
        sex: Option<SexInput<'_>>,
        personal_name_length: Option<i64>,
    ) -> PyResult<GeneratedName> {
        let length = personal_name_length
            .map(usize::try_from)
            .transpose()
            .map_err(|_| value_error(GenerationError::InvalidNameLength))?;
        self.0
            .name(sex.map(SexInput::into_sex).transpose()?, length)
            .map(GeneratedName)
            .map_err(value_error)
    }

    /// Generate a card valid today. Omitted age bounds and birthplace use the bundled defaults.
    #[pyo3(signature = (
        *,
        sex=None,
        min_age=AgeBound::default(),
        max_age=AgeBound::default(),
        birthplace=None,
    ))]
    fn card(
        &mut self,
        py: Python<'_>,
        sex: Option<SexInput<'_>>,
        min_age: AgeBound,
        max_age: AgeBound,
        birthplace: Option<SymbolInput<'_>>,
    ) -> PyResult<Card> {
        self.card_on(crate::today(py)?, sex, min_age, max_age, birthplace)
    }

    /// Generate a card valid on the supplied date. Age bounds are inclusive and default to the bundled settings.
    #[pyo3(signature = (
        reference_date,
        *,
        sex=None,
        min_age=AgeBound::default(),
        max_age=AgeBound::default(),
        birthplace=None,
    ))]
    fn card_on(
        &mut self,
        reference_date: NaiveDate,
        sex: Option<SexInput<'_>>,
        min_age: AgeBound,
        max_age: AgeBound,
        birthplace: Option<SymbolInput<'_>>,
    ) -> PyResult<Card> {
        let (min_age, max_age) = match (min_age.0, max_age.0) {
            (Some(min), Some(max)) => (min, max),
            (min, max) => {
                let (default_min, default_max) =
                    CardGenerationOptions::default().ages().into_inner();
                (min.unwrap_or(default_min), max.unwrap_or(default_max))
            }
        };
        let options = CardGenerationOptions::new(
            min_age..=max_age,
            birthplace.map(SymbolInput::into_symbol).transpose()?,
        )
        .map_err(value_error)?;
        self.0
            .card_with_options(
                reference_date,
                sex.map(SexInput::into_sex).transpose()?,
                options,
            )
            .map(Card)
            .map_err(value_error)
    }
}
