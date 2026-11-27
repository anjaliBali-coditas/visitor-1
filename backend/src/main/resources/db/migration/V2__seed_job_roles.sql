-- Starter job roles with their allotted interview time (TA can edit these from the app)
insert into job_roles (title, department, slot_minutes, description, active, created_at, updated_at) values
  ('Java Developer',      'Engineering', 90, 'Backend developer - technical round', true, current_timestamp, current_timestamp),
  ('Angular Developer',   'Engineering', 90, 'Frontend developer - technical round', true, current_timestamp, current_timestamp),
  ('QA Engineer',         'Engineering', 60, 'Manual / automation testing',          true, current_timestamp, current_timestamp),
  ('Business Analyst',    'Delivery',    60, null,                                   true, current_timestamp, current_timestamp),
  ('HR Executive',        'People',      45, null,                                   true, current_timestamp, current_timestamp);
