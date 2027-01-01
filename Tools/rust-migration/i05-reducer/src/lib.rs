//! Candidate pure local-state reducer for the synthetic I04 contract.
//!
//! This is not production behavior evidence. It has no storage, network, UI,
//! or effect executor. The Java reference must be compared before integration.

use std::collections::{BTreeMap, BTreeSet};

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct State {
    pub owner_account: String,
    pub owner_generation: u64,
    pub revision: u64,
    pub flags: BTreeMap<String, bool>,
    pub count: i64,
    pub pending_effects: Vec<Intent>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Intent {
    pub id: String,
    pub kind: String,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Operation {
    IncrementOnce { by: i64 },
    SetFlag { key: String, value: bool },
    EmitIntent { intent: Intent },
    CancelIntent { intent_id: String },
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Event {
    pub event_id: String,
    pub account: String,
    pub generation: u64,
    pub revision: u64,
    pub operation: Operation,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum IgnoreReason {
    EmptyEventId,
    WrongAccount,
    StaleGeneration,
    DuplicateEventId,
    RevisionAlreadyCommitted,
    ConflictingRevision,
    IntentNotPending,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Ignored {
    pub event_id: String,
    pub reason: IgnoreReason,
}

#[derive(Clone, Debug, PartialEq, Eq, Default)]
pub struct Report {
    pub ignored: Vec<Ignored>,
    pub held: Vec<String>,
    pub applied: Vec<String>,
    pub cancelled: Vec<String>,
}

#[derive(Clone, Debug)]
pub struct Reducer {
    pub state: State,
    seen: BTreeSet<String>,
    held: BTreeMap<u64, Event>,
}

impl Reducer {
    pub fn new(state: State) -> Self {
        Self { state, seen: BTreeSet::new(), held: BTreeMap::new() }
    }

    /// Accepts a batch and applies only contiguous revisions for the current owner.
    /// Future revisions remain held until the missing revisions arrive.
    pub fn apply_batch(&mut self, events: impl IntoIterator<Item = Event>) -> Report {
        let mut report = Report::default();
        for event in events {
            // An empty key would make every subsequent empty-ID event appear
            // to be the same already-seen event. Reject it before dedupe or
            // revision handling can mutate reducer state.
            if event.event_id.is_empty() {
                report.ignored.push(ignore(&event, IgnoreReason::EmptyEventId));
                continue;
            }
            if event.account != self.state.owner_account {
                report.ignored.push(ignore(&event, IgnoreReason::WrongAccount));
                continue;
            }
            if event.generation != self.state.owner_generation {
                report.ignored.push(ignore(&event, IgnoreReason::StaleGeneration));
                continue;
            }
            if self.seen.contains(&event.event_id)
                || self.held.values().any(|e| e.event_id == event.event_id)
            {
                report.ignored.push(ignore(&event, IgnoreReason::DuplicateEventId));
                continue;
            }
            if event.revision <= self.state.revision {
                report.ignored.push(ignore(&event, IgnoreReason::RevisionAlreadyCommitted));
                continue;
            }
            if self.state.revision.checked_add(1) != Some(event.revision) {
                if self.held.contains_key(&event.revision) {
                    report.ignored.push(ignore(&event, IgnoreReason::ConflictingRevision));
                } else {
                    report.held.push(event.event_id.clone());
                    self.held.insert(event.revision, event);
                }
                continue;
            }
            self.apply_contiguous(event, &mut report);
            loop {
                let Some(next) = self.state.revision.checked_add(1) else { break };
                let Some(held) = self.held.remove(&next) else { break };
                self.apply_contiguous(held, &mut report);
            }
        }
        report
    }

    fn apply_contiguous(&mut self, event: Event, report: &mut Report) {
        self.seen.insert(event.event_id.clone());
        self.state.revision = event.revision;
        match event.operation {
            Operation::IncrementOnce { by } => self.state.count = self.state.count.saturating_add(by),
            Operation::SetFlag { key, value } => { self.state.flags.insert(key, value); },
            Operation::EmitIntent { intent } => self.state.pending_effects.push(intent),
            Operation::CancelIntent { intent_id } => {
                let before = self.state.pending_effects.len();
                self.state.pending_effects.retain(|i| i.id != intent_id);
                if self.state.pending_effects.len() != before {
                    report.cancelled.push(intent_id);
                } else {
                    report.ignored.push(Ignored { event_id: event.event_id.clone(), reason: IgnoreReason::IntentNotPending });
                }
            }
        }
        report.applied.push(event.event_id);
    }
}

fn ignore(event: &Event, reason: IgnoreReason) -> Ignored {
    Ignored { event_id: event.event_id.clone(), reason }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn state(account: &str, generation: u64, revision: u64) -> State {
        State { owner_account: account.into(), owner_generation: generation, revision,
            flags: BTreeMap::new(), count: 0, pending_effects: vec![] }
    }
    fn ev(id: &str, account: &str, generation: u64, revision: u64, operation: Operation) -> Event {
        Event { event_id: id.into(), account: account.into(), generation, revision, operation }
    }

    #[test]
    fn duplicate_and_contiguous_events_apply_once() {
        let mut r = Reducer::new(state("acct-a", 7, 0));
        let inc = ev("e1", "acct-a", 7, 1, Operation::IncrementOnce { by: 1 });
        let out = r.apply_batch([inc.clone(), inc, ev("e2", "acct-a", 7, 2,
            Operation::SetFlag { key: "saved".into(), value: true })]);
        assert_eq!(r.state.revision, 2);
        assert_eq!(r.state.count, 1);
        assert_eq!(r.state.flags.get("saved"), Some(&true));
        assert!(out.ignored.iter().any(|i| i.reason == IgnoreReason::DuplicateEventId));
    }

    #[test]
    fn future_revision_is_held_then_drained_when_gap_fills() {
        let mut r = Reducer::new(state("acct-b", 3, 0));
        let held = ev("e2", "acct-b", 3, 2, Operation::SetFlag { key: "ready".into(), value: true });
        let first = r.apply_batch([held]);
        assert_eq!(first.held, ["e2"]);
        assert_eq!(r.state.revision, 0);
        let second = r.apply_batch([ev("e1", "acct-b", 3, 1, Operation::IncrementOnce { by: 2 })]);
        assert_eq!(second.applied, ["e1", "e2"]);
        assert_eq!(r.state.revision, 2);
        assert_eq!(r.state.count, 2);
        assert_eq!(r.state.flags.get("ready"), Some(&true));
    }

    #[test]
    fn owner_and_generation_mismatch_are_ignored() {
        let mut r = Reducer::new(state("acct-d", 11, 0));
        let out = r.apply_batch([
            ev("old", "acct-d", 10, 1, Operation::SetFlag { key: "stale".into(), value: true }),
            ev("other", "acct-e", 11, 1, Operation::IncrementOnce { by: 99 }),
        ]);
        assert_eq!(r.state.revision, 0);
        assert_eq!(out.ignored.iter().map(|i| i.reason.clone()).collect::<Vec<_>>(),
            [IgnoreReason::StaleGeneration, IgnoreReason::WrongAccount]);
    }

    #[test]
    fn cancellation_removes_only_pending_intent_and_never_executes_effects() {
        let mut r = Reducer::new(state("acct-f", 2, 0));
        let out = r.apply_batch([
            ev("request", "acct-f", 2, 1, Operation::EmitIntent { intent: Intent { id: "i1".into(), kind: "refresh".into() } }),
            ev("cancel", "acct-f", 2, 2, Operation::CancelIntent { intent_id: "i1".into() }),
        ]);
        assert!(r.state.pending_effects.is_empty());
        assert_eq!(out.cancelled, ["i1"]);
        assert_eq!(out.applied.len(), 2); // intents are emitted as data only; never executed here
    }
}
