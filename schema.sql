-- schema.sql — Personal Goal Gate App (Android / Room / SQLite)
-- Timestamps: epoch ms (UTC). Dates: local 'YYYY-MM-DD'.

PRAGMA foreign_keys = ON;

-- Categories
CREATE TABLE category (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL UNIQUE
);

-- Goals
CREATE TABLE goal (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  title TEXT NOT NULL,
  type TEXT NOT NULL CHECK (type IN ('big','medium','small','action')),
  parent_id INTEGER REFERENCES goal(id) ON DELETE SET NULL,
  status TEXT NOT NULL DEFAULT 'bank'
    CHECK (status IN ('bank','active','free_time','achieved','archived')),
  priority INTEGER CHECK (priority IS NULL OR (priority BETWEEN 0 AND 10)),
  time_window_start INTEGER,
  time_window_end INTEGER,
  time_window_reviewed INTEGER NOT NULL DEFAULT 0 CHECK (time_window_reviewed IN (0,1)),
  why_note TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  CHECK (parent_id IS NULL OR parent_id <> id),
  CHECK (time_window_end IS NULL OR time_window_start IS NULL OR time_window_end > time_window_start),
  CHECK (status <> 'active' OR priority IS NOT NULL),
  CHECK (status <> 'active' OR type IN ('medium','small'))
);
CREATE INDEX idx_goal_parent ON goal(parent_id);
CREATE INDEX idx_goal_status ON goal(status);
CREATE INDEX idx_goal_type ON goal(type);

-- Goal ↔ Category
CREATE TABLE goal_category (
  goal_id INTEGER NOT NULL REFERENCES goal(id) ON DELETE CASCADE,
  category_id INTEGER NOT NULL REFERENCES category(id) ON DELETE CASCADE,
  inherited INTEGER NOT NULL DEFAULT 0 CHECK (inherited IN (0,1)),
  PRIMARY KEY (goal_id, category_id)
);

-- Rewards
CREATE TABLE reward (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  goal_id INTEGER NOT NULL REFERENCES goal(id) ON DELETE CASCADE,
  body TEXT NOT NULL,
  triggered_at INTEGER
);
CREATE INDEX idx_reward_goal ON reward(goal_id);

-- Habits
CREATE TABLE habit (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  section TEXT NOT NULL CHECK (section IN ('morning','night','other')),
  schedule_type TEXT NOT NULL DEFAULT 'daily'
    CHECK (schedule_type IN ('daily','weekdays','weekly_count','custom')),
  schedule_data TEXT,
  archived INTEGER NOT NULL DEFAULT 0 CHECK (archived IN (0,1)),
  created_at INTEGER NOT NULL
);
CREATE INDEX idx_habit_section ON habit(section);

CREATE TABLE habit_group (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE TABLE habit_group_member (
  group_id INTEGER NOT NULL REFERENCES habit_group(id) ON DELETE CASCADE,
  habit_id INTEGER NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
  PRIMARY KEY (group_id, habit_id)
);

CREATE TABLE habit_check (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  habit_id INTEGER NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
  date TEXT NOT NULL,
  checked_at INTEGER NOT NULL,
  UNIQUE (habit_id, date)
);
CREATE INDEX idx_habit_check_date ON habit_check(date);

-- Action checks
CREATE TABLE action_check (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  goal_id INTEGER NOT NULL REFERENCES goal(id) ON DELETE CASCADE,
  date TEXT NOT NULL,
  checked_at INTEGER NOT NULL,
  UNIQUE (goal_id, date)
);
CREATE INDEX idx_action_check_date ON action_check(date);
CREATE INDEX idx_action_check_goal ON action_check(goal_id);

-- App rules
CREATE TABLE app_rule (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  app_package TEXT NOT NULL UNIQUE,
  app_label TEXT NOT NULL,
  enabled INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0,1)),
  unlock_until TEXT,  -- 'end_of_day' | 'HH:MM' | NULL
  relock_at TEXT,     -- 'HH:MM' | NULL
  created_at INTEGER NOT NULL
);

CREATE TABLE app_rule_requirement (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  app_rule_id INTEGER NOT NULL REFERENCES app_rule(id) ON DELETE CASCADE,
  source_type TEXT NOT NULL CHECK (source_type IN ('habit','routine','action')),
  source_id INTEGER NOT NULL,
  position INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX idx_req_rule ON app_rule_requirement(app_rule_id);

-- Gate events
CREATE TABLE gate_event (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  app_rule_id INTEGER NOT NULL REFERENCES app_rule(id) ON DELETE CASCADE,
  event_type TEXT NOT NULL CHECK (event_type IN ('unlocked','relocked','bypassed')),
  occurred_at INTEGER NOT NULL
);
CREATE INDEX idx_gate_event_rule ON gate_event(app_rule_id);

-- Bypass events (silent)
CREATE TABLE bypass_event (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  app_rule_id INTEGER NOT NULL REFERENCES app_rule(id) ON DELETE CASCADE,
  occurred_at INTEGER NOT NULL
);

-- Reflection events
CREATE TABLE reflection_event (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  kind TEXT NOT NULL CHECK (kind IN ('hiatus','weekly_review','window_passed')),
  payload TEXT,  -- JSON
  occurred_at INTEGER NOT NULL
);
CREATE INDEX idx_reflection_kind ON reflection_event(kind);

-- Message templates (user-authored, editable)
CREATE TABLE message_template (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  context TEXT NOT NULL CHECK (context IN (
    'hiatus','morning','night','done_prompt','bypass_screen',
    'demote_prompt','edit_prompt','delete_prompt','general'
  )),
  body TEXT NOT NULL,
  active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX idx_msg_ctx ON message_template(context);

-- Settings
CREATE TABLE settings (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);