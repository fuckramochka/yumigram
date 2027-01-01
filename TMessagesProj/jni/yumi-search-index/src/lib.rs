//! Isolated bounded search-index model for synthetic data only.
//!
//! This crate is not linked into the Android app. Account IDs are explicit
//! partitions; callers must still bind them to a trusted account generation.

use std::collections::{HashMap, HashSet};

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct SearchHit {
    pub stable_id: i64,
    pub text: String,
}

#[derive(Clone, Debug)]
struct Entry {
    text: String,
    folded: String,
    touched: u64,
}

/// Capacity-bounded index partitioned by account key and owner generation.
///
/// `stable_id` remains the source row identity and is never synthesized from
/// insertion order. Capacity applies independently to each account generation.
#[derive(Debug)]
pub struct AccountSearchIndex {
    capacity_per_account: usize,
    tick: u64,
    accounts: HashMap<(i32, u64), HashMap<i64, Entry>>,
    active_generations: HashMap<i32, u64>,
    deactivated_accounts: HashSet<i32>,
}

impl AccountSearchIndex {
    pub fn new(capacity_per_account: usize) -> Self {
        Self {
            capacity_per_account,
            tick: 0,
            accounts: HashMap::new(),
            active_generations: HashMap::new(),
            deactivated_accounts: HashSet::new(),
        }
    }

    /// Makes one monotonically newer incarnation current for an account slot.
    /// Activating a new incarnation drops cached rows from the prior one, and
    /// a delayed activation for an older generation is rejected.
    pub fn activate_generation(&mut self, account: i32, generation: u64) -> bool {
        // Generation zero is reserved for the initial legacy-compatible owner.
        // Once the slot has been explicitly deactivated, rebinding must supply
        // a fresh nonzero generation so delayed legacy calls cannot reactivate it.
        if self.deactivated_accounts.contains(&account) && generation == 0 {
            return false;
        }
        if let Some(&current) = self.active_generations.get(&account) {
            if generation < current {
                return false;
            }
            if generation == current {
                return true;
            }
            self.accounts.retain(|(entry_account, entry_generation), _| {
                *entry_account != account || *entry_generation == generation
            });
        }
        self.active_generations.insert(account, generation);
        self.deactivated_accounts.remove(&account);
        true
    }

    /// Invalidates an account slot and all of its indexed rows.
    pub fn deactivate_account(&mut self, account: i32) {
        self.active_generations.remove(&account);
        self.accounts.retain(|(entry_account, _), _| *entry_account != account);
        self.deactivated_accounts.insert(account);
    }

    /// Advance the LRU clock without allowing `u64` wraparound to make the
    /// newest entries appear oldest. Renumbering preserves relative age; ties
    /// are resolved by stable partition and row identity for deterministic
    /// eviction after a renumber.
    fn next_tick(&mut self) -> u64 {
        if self.tick == u64::MAX {
            let mut ages: Vec<(u64, i32, u64, i64)> = self.accounts
                .iter()
                .flat_map(|(&(account, generation), entries)| entries.iter().map(
                    move |(&stable_id, entry)| (entry.touched, account, generation, stable_id)
                ))
                .collect();
            ages.sort_unstable();
            self.tick = 0;
            for (index, (_, account, generation, stable_id)) in ages.into_iter().enumerate() {
                if let Some(entry) = self.accounts.get_mut(&(account, generation))
                    .and_then(|entries| entries.get_mut(&stable_id))
                {
                    entry.touched = index as u64 + 1;
                }
                self.tick = index as u64 + 1;
            }
        }
        self.tick += 1;
        self.tick
    }

    pub fn upsert(&mut self, account: i32, stable_id: i64, text: impl Into<String>) {
        if !self.active_generations.contains_key(&account) {
            if !self.activate_generation(account, 0) {
                return;
            }
        }
        self.upsert_for_generation(account, 0, stable_id, text);
    }

    /// Inserts into one account incarnation. The generation must be advanced
    /// whenever an account slot is rebound, so late work for the previous
    /// owner cannot populate the new owner's partition.
    pub fn upsert_for_generation(
        &mut self,
        account: i32,
        generation: u64,
        stable_id: i64,
        text: impl Into<String>,
    ) {
        if self.active_generations.get(&account) != Some(&generation) {
            return;
        }
        if self.capacity_per_account == 0 {
            return;
        }
        let touched = self.next_tick();
        let text = text.into();
        let account_entries = self.accounts.entry((account, generation)).or_default();
        account_entries.insert(stable_id, Entry {
            folded: text.to_lowercase(),
            text,
            touched,
        });
        while account_entries.len() > self.capacity_per_account {
            // A search refreshes all hits with one clock value, so multiple
            // entries can be equally old. HashMap iteration order is random;
            // use source identity as the stable tie-breaker for eviction.
            if let Some((&victim, _)) = account_entries
                .iter()
                .min_by_key(|(&stable_id, entry)| (entry.touched, stable_id))
            {
                account_entries.remove(&victim);
            } else {
                break;
            }
        }
    }

    pub fn search(&mut self, account: i32, query: &str) -> Vec<SearchHit> {
        self.search_for_generation(account, 0, query)
    }

    /// Searches only the requested account incarnation. A stale generation
    /// receives no results even if its account slot has since been reused.
    pub fn search_for_generation(
        &mut self,
        account: i32,
        generation: u64,
        query: &str,
    ) -> Vec<SearchHit> {
        if self.active_generations.get(&account) != Some(&generation) {
            return Vec::new();
        }
        let touched = self.next_tick();
        let folded_query = query.trim().to_lowercase();
        let Some(entries) = self.accounts.get_mut(&(account, generation)) else { return Vec::new() };
        let mut hits = Vec::new();
        for (&stable_id, entry) in entries.iter_mut() {
            if entry.folded.contains(&folded_query) {
                entry.touched = touched;
                hits.push(SearchHit { stable_id, text: entry.text.clone() });
            }
        }
        // Stable, source-identity ordering; this prototype does not infer
        // relevance ranking or dialog ordering semantics.
        hits.sort_by_key(|hit| hit.stable_id);
        hits
    }

    pub fn remove(&mut self, account: i32, stable_id: i64) -> bool {
        self.remove_for_generation(account, 0, stable_id)
    }

    pub fn remove_for_generation(&mut self, account: i32, generation: u64, stable_id: i64) -> bool {
        if self.active_generations.get(&account) != Some(&generation) {
            return false;
        }
        self.accounts
            .get_mut(&(account, generation))
            .and_then(|entries| entries.remove(&stable_id))
            .is_some()
    }

    pub fn clear_account(&mut self, account: i32) {
        self.deactivate_account(account);
    }

    pub fn clear_generation(&mut self, account: i32, generation: u64) {
        self.accounts.remove(&(account, generation));
    }

    pub fn len_for(&self, account: i32) -> usize {
        self.accounts
            .iter()
            .filter(|((entry_account, _), _)| *entry_account == account)
            .map(|(_, entries)| entries.len())
            .sum()
    }

    pub fn len_for_generation(&self, account: i32, generation: u64) -> usize {
        self.accounts.get(&(account, generation)).map_or(0, HashMap::len)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn capacity_and_lru_eviction_are_bounded() {
        let mut index = AccountSearchIndex::new(2);
        index.upsert(0, 10, "alpha");
        index.upsert(0, 20, "beta");
        assert_eq!(index.search(0, "alpha")[0].stable_id, 10); // refresh 10
        index.upsert(0, 30, "gamma");
        assert_eq!(index.len_for(0), 2);
        assert!(index.search(0, "beta").is_empty());
        assert_eq!(index.search(0, "alpha")[0].stable_id, 10);
        assert_eq!(index.search(0, "gamma")[0].stable_id, 30);
    }

    #[test]
    fn account_partitions_never_cross_return() {
        let mut index = AccountSearchIndex::new(4);
        index.upsert(0, 77, "synthetic secret alpha");
        index.upsert(1, 77, "synthetic secret beta");
        assert_eq!(index.search(0, "beta").len(), 0);
        assert_eq!(index.search(1, "alpha").len(), 0);
        assert_eq!(index.search(0, "alpha")[0].stable_id, 77);
    }

    #[test]
    fn zero_capacity_and_removal_are_safe() {
        let mut zero = AccountSearchIndex::new(0);
        zero.upsert(0, 1, "never stored");
        assert_eq!(zero.len_for(0), 0);
        let mut index = AccountSearchIndex::new(1);
        index.upsert(0, -2, "channel");
        assert!(index.remove(0, -2));
        assert!(!index.remove(0, -2));
        index.upsert(0, i64::MIN, "signed identity");
        assert_eq!(index.search(0, "signed")[0].stable_id, i64::MIN);
    }

    #[test]
    fn account_clear_drops_only_that_partition() {
        let mut index = AccountSearchIndex::new(2);
        index.upsert(0, 1, "alpha");
        index.upsert(1, 2, "beta");
        index.clear_account(0);
        assert_eq!(index.len_for(0), 0);
        assert_eq!(index.search(1, "beta")[0].stable_id, 2);
    }
}
