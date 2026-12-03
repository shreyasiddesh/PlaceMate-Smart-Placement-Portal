-- =====================================================================
-- PlaceMate - V2: SAFE sample data for development and demos.
-- * All emails use the reserved ".test" domain (no real people).
-- * password_hash is an intentionally INVALID placeholder ('!SAMPLE_NO_LOGIN'):
--   it is not a BCrypt hash, so these accounts cannot log in until Phase 2
--   provides a proper way to set passwords. No real or default password exists.
-- * Rows reference each other through natural keys (email, name) instead of
--   hard-coded ids, so the script works regardless of auto-increment values.
-- =====================================================================

-- ---------- users ----------
INSERT INTO users (email, password_hash, role) VALUES
    ('admin@placemate.test',      '!SAMPLE_NO_LOGIN', 'ADMIN'),
    ('student1@placemate.test',   '!SAMPLE_NO_LOGIN', 'STUDENT'),
    ('student2@placemate.test',   '!SAMPLE_NO_LOGIN', 'STUDENT'),
    ('student3@placemate.test',   '!SAMPLE_NO_LOGIN', 'STUDENT'),
    ('recruiter1@placemate.test', '!SAMPLE_NO_LOGIN', 'RECRUITER'),
    ('recruiter2@placemate.test', '!SAMPLE_NO_LOGIN', 'RECRUITER');

-- ---------- companies ----------
INSERT INTO companies (name, industry, website, location, description, verified) VALUES
    ('TechNova Solutions',  'Software',  'https://technova.example.test',  'Bengaluru', 'Product engineering company building enterprise Java platforms.', TRUE),
    ('DataBridge Analytics','Analytics', 'https://databridge.example.test','Hyderabad', 'Data engineering and business intelligence services.', TRUE),
    ('CloudCraft Systems',  'Cloud',     'https://cloudcraft.example.test','Pune',      'Cloud migration and DevOps consulting.', FALSE);

-- ---------- students ----------
INSERT INTO students (user_id, full_name, roll_no, branch, cgpa, graduation_year, phone, summary)
SELECT u.id, 'Aarav Sharma', 'CS2022001', 'Computer Science', 8.45, 2026, '9000000001',
       'Final-year CS student interested in backend development.'
FROM users u WHERE u.email = 'student1@placemate.test';
INSERT INTO students (user_id, full_name, roll_no, branch, cgpa, graduation_year, phone, summary)
SELECT u.id, 'Diya Patel', 'IT2022014', 'Information Technology', 7.20, 2026, '9000000002',
       'Enjoys databases and data analysis.'
FROM users u WHERE u.email = 'student2@placemate.test';
INSERT INTO students (user_id, full_name, roll_no, branch, cgpa, graduation_year, phone, summary)
SELECT u.id, 'Rohan Iyer', 'EC2022033', 'Electronics', 6.10, 2026, '9000000003',
       'Learning programming; looking for internships.'
FROM users u WHERE u.email = 'student3@placemate.test';

-- ---------- recruiters (recruiter2 is NOT approved: demonstrates the approval rule) ----------
INSERT INTO recruiters (user_id, company_id, full_name, designation, phone, approved)
SELECT u.id, c.id, 'Meera Nair', 'Talent Acquisition Lead', '9100000001', TRUE
FROM users u, companies c
WHERE u.email = 'recruiter1@placemate.test' AND c.name = 'TechNova Solutions';
INSERT INTO recruiters (user_id, company_id, full_name, designation, phone, approved)
SELECT u.id, c.id, 'Karan Mehta', 'HR Manager', '9100000002', FALSE
FROM users u, companies c
WHERE u.email = 'recruiter2@placemate.test' AND c.name = 'DataBridge Analytics';

-- ---------- skills ----------
INSERT INTO skills (name, category) VALUES
    ('Java',            'Programming'),
    ('Spring Boot',     'Framework'),
    ('Hibernate',       'Framework'),
    ('SQL',             'Database'),
    ('MySQL',           'Database'),
    ('JavaScript',      'Programming'),
    ('HTML',            'Web'),
    ('CSS',             'Web'),
    ('Python',          'Programming'),
    ('Git',             'Tools'),
    ('REST API',        'Backend'),
    ('Data Structures', 'Computer Science'),
    ('OOP',             'Computer Science'),
    ('Docker',          'DevOps'),
    ('Communication',   'Soft Skill'),
    ('Problem Solving', 'Soft Skill');

-- ---------- student_skills ----------
INSERT INTO student_skills (student_id, skill_id, proficiency)
SELECT s.id, k.id, 4 FROM students s, skills k
WHERE s.roll_no = 'CS2022001' AND k.name IN ('Java', 'Spring Boot', 'SQL', 'OOP');
INSERT INTO student_skills (student_id, skill_id, proficiency)
SELECT s.id, k.id, 3 FROM students s, skills k
WHERE s.roll_no = 'CS2022001' AND k.name IN ('Git', 'Data Structures');
INSERT INTO student_skills (student_id, skill_id, proficiency)
SELECT s.id, k.id, 4 FROM students s, skills k
WHERE s.roll_no = 'IT2022014' AND k.name IN ('SQL', 'MySQL', 'Python');
INSERT INTO student_skills (student_id, skill_id, proficiency)
SELECT s.id, k.id, 2 FROM students s, skills k
WHERE s.roll_no = 'EC2022033' AND k.name IN ('Python', 'HTML');

-- ---------- education & projects ----------
INSERT INTO student_education (student_id, level, institution, board_university, percentage, year_of_passing)
SELECT s.id, 'B.Tech', 'Sample Institute of Technology', 'Sample University', 84.50, 2026
FROM students s WHERE s.roll_no = 'CS2022001';
INSERT INTO student_education (student_id, level, institution, board_university, percentage, year_of_passing)
SELECT s.id, '12th', 'Sample Public School', 'CBSE', 91.20, 2022
FROM students s WHERE s.roll_no = 'CS2022001';
INSERT INTO student_projects (student_id, title, description, tech_stack, project_url)
SELECT s.id, 'Library Management System', 'Console and web based library system with fine calculation.', 'Java, MySQL, JDBC', NULL
FROM students s WHERE s.roll_no = 'CS2022001';

-- ---------- jobs ----------
INSERT INTO jobs (company_id, posted_by_user_id, title, description, location, job_type,
                  salary_min, salary_max, min_cgpa, eligible_branches, deadline, status)
SELECT c.id, u.id, 'Junior Java Developer',
       'Build and maintain REST services using Java, Spring Boot and MySQL.',
       'Bengaluru', 'FULL_TIME', 500000.00, 800000.00, 7.00,
       'Computer Science,Information Technology', DATE '2027-03-31', 'OPEN'
FROM companies c, users u
WHERE c.name = 'TechNova Solutions' AND u.email = 'recruiter1@placemate.test';
INSERT INTO jobs (company_id, posted_by_user_id, title, description, location, job_type,
                  salary_min, salary_max, min_cgpa, eligible_branches, deadline, status)
SELECT c.id, u.id, 'Backend Engineering Intern',
       'Six-month internship working on Spring Boot microservices.',
       'Bengaluru', 'INTERNSHIP', 20000.00, 30000.00, 6.50,
       'Computer Science,Information Technology,Electronics', DATE '2027-02-15', 'OPEN'
FROM companies c, users u
WHERE c.name = 'TechNova Solutions' AND u.email = 'recruiter1@placemate.test';
INSERT INTO jobs (company_id, posted_by_user_id, title, description, location, job_type,
                  salary_min, salary_max, min_cgpa, eligible_branches, deadline, status)
SELECT c.id, u.id, 'SQL Data Analyst',
       'Write complex SQL queries and build dashboards for client reports.',
       'Hyderabad', 'FULL_TIME', 400000.00, 650000.00, 6.50,
       'Computer Science,Information Technology', DATE '2027-04-30', 'OPEN'
FROM companies c, users u
WHERE c.name = 'DataBridge Analytics' AND u.email = 'admin@placemate.test';
INSERT INTO jobs (company_id, posted_by_user_id, title, description, location, job_type,
                  salary_min, salary_max, min_cgpa, eligible_branches, deadline, status)
SELECT c.id, u.id, 'Cloud Support Associate',
       'Entry-level cloud operations role (position filled).',
       'Pune', 'FULL_TIME', 350000.00, 500000.00, 6.00,
       NULL, DATE '2026-06-30', 'CLOSED'
FROM companies c, users u
WHERE c.name = 'CloudCraft Systems' AND u.email = 'admin@placemate.test';

-- ---------- job_skills ----------
INSERT INTO job_skills (job_id, skill_id, mandatory)
SELECT j.id, k.id, TRUE FROM jobs j, skills k
WHERE j.title = 'Junior Java Developer' AND k.name IN ('Java', 'Spring Boot', 'SQL');
INSERT INTO job_skills (job_id, skill_id, mandatory)
SELECT j.id, k.id, FALSE FROM jobs j, skills k
WHERE j.title = 'Junior Java Developer' AND k.name IN ('Git', 'REST API');
INSERT INTO job_skills (job_id, skill_id, mandatory)
SELECT j.id, k.id, TRUE FROM jobs j, skills k
WHERE j.title = 'Backend Engineering Intern' AND k.name IN ('Java', 'OOP');
INSERT INTO job_skills (job_id, skill_id, mandatory)
SELECT j.id, k.id, TRUE FROM jobs j, skills k
WHERE j.title = 'SQL Data Analyst' AND k.name IN ('SQL', 'MySQL');

-- ---------- one sample application ----------
INSERT INTO applications (student_id, job_id, status, remarks)
SELECT s.id, j.id, 'SHORTLISTED', 'Strong Java fundamentals.'
FROM students s, jobs j
WHERE s.roll_no = 'CS2022001' AND j.title = 'Junior Java Developer';

-- ---------- interview question bank ----------
INSERT INTO interview_questions (category, interview_type, difficulty, question_text, model_answer, expected_keywords, max_score, time_limit_sec) VALUES
 ('JAVA','TECHNICAL','EASY','What is the difference between JDK, JRE and JVM?',
  'JVM executes bytecode and is platform specific. JRE is JVM plus core libraries needed to run programs. JDK is JRE plus development tools like the compiler (javac) and debugger.',
  'jvm,jre,jdk,bytecode,compiler,libraries', 10, 120),
 ('JAVA','TECHNICAL','EASY','Why is String immutable in Java?',
  'String objects cannot be changed after creation. This enables the string pool, makes strings thread safe, secure for use as keys and class loading, and allows hashcode caching.',
  'immutable,string pool,thread safe,hashcode,security', 10, 120),
 ('JAVA','TECHNICAL','MEDIUM','Explain the difference between ArrayList and LinkedList.',
  'ArrayList uses a dynamic array giving fast random access O(1) but slow insertion in the middle. LinkedList uses doubly linked nodes giving fast insertion and deletion but O(n) access.',
  'dynamic array,doubly linked,random access,insertion,o(n)', 10, 150),
 ('JAVA','TECHNICAL','MEDIUM','How does HashMap work internally?',
  'HashMap stores entries in buckets using the hashCode of the key. Collisions are handled with linked lists or balanced trees. equals() is used to find the exact key and the table resizes when the load factor is exceeded.',
  'hashcode,equals,bucket,collision,load factor,resize', 10, 180),
 ('JAVA','TECHNICAL','HARD','Explain how garbage collection works in Java.',
  'The JVM automatically reclaims memory of unreachable objects. The heap is divided into young and old generations. Minor GC cleans the young generation, major GC cleans the old generation, using mark and sweep or compaction.',
  'heap,unreachable,young generation,old generation,mark,sweep', 10, 180),
 ('SQL','TECHNICAL','EASY','What is the difference between WHERE and HAVING?',
  'WHERE filters rows before grouping and cannot use aggregate functions. HAVING filters groups after GROUP BY and can use aggregates.',
  'filter,group by,aggregate,before,after', 10, 120),
 ('SQL','TECHNICAL','MEDIUM','Explain the types of SQL joins.',
  'INNER JOIN returns matching rows. LEFT JOIN returns all left rows with matches or nulls. RIGHT JOIN returns all right rows. FULL JOIN returns all rows from both. CROSS JOIN returns the cartesian product.',
  'inner,left,right,full,cross,matching,null', 10, 150),
 ('SQL','TECHNICAL','HARD','What is an index and when can it hurt performance?',
  'An index is a data structure, typically a B-tree, that speeds up lookups. It slows down inserts, updates and deletes and uses extra storage, so avoid over-indexing write heavy tables.',
  'b-tree,lookup,insert,update,storage,write', 10, 180),
 ('DBMS','TECHNICAL','EASY','What are ACID properties?',
  'Atomicity means all or nothing. Consistency keeps the database valid. Isolation keeps concurrent transactions independent. Durability means committed data survives failures.',
  'atomicity,consistency,isolation,durability,transaction', 10, 120),
 ('DBMS','TECHNICAL','MEDIUM','Explain normalization and its normal forms.',
  'Normalization organizes data to reduce redundancy and anomalies. 1NF requires atomic values, 2NF removes partial dependencies, 3NF removes transitive dependencies, BCNF strengthens 3NF.',
  '1nf,2nf,3nf,redundancy,dependency,anomaly', 10, 150),
 ('DBMS','TECHNICAL','MEDIUM','What is the difference between primary key and foreign key?',
  'A primary key uniquely identifies each row and cannot be null. A foreign key references the primary key of another table to enforce referential integrity.',
  'unique,null,reference,referential integrity,table', 10, 120),
 ('OOP','TECHNICAL','EASY','What are the four pillars of OOP?',
  'Encapsulation bundles data and methods and hides internal state. Abstraction exposes essential features. Inheritance reuses code from a parent class. Polymorphism lets one interface have many forms.',
  'encapsulation,abstraction,inheritance,polymorphism', 10, 120),
 ('OOP','TECHNICAL','MEDIUM','Explain method overloading versus overriding.',
  'Overloading means same method name with different parameters in the same class, resolved at compile time. Overriding means a subclass redefines a parent method with the same signature, resolved at runtime.',
  'overloading,overriding,compile time,runtime,signature,subclass', 10, 150),
 ('OOP','TECHNICAL','MEDIUM','What is the difference between an abstract class and an interface?',
  'An abstract class can have state, constructors and concrete methods and supports single inheritance. An interface defines a contract, a class can implement many, and it can have default methods.',
  'abstract,interface,multiple,default,constructor,contract', 10, 150),
 ('HR','HR','EASY','Tell me about yourself.',
  'Brief introduction covering education, key skills and projects, relevant experience and career goal linked to the role.',
  'education,skills,projects,experience,goal', 10, 120),
 ('HR','HR','MEDIUM','Describe a challenge you faced in a project and how you handled it.',
  'Use the STAR method: describe the Situation and Task, the Action you took, and the measurable Result and what you learned.',
  'situation,task,action,result,learned,team', 10, 180),
 ('HR','HR','EASY','Why should we hire you?',
  'Match your skills and projects to the job requirements, show willingness to learn, teamwork and commitment.',
  'skills,learn,team,contribute,value', 10, 120);

-- ---------- one sample notification ----------
INSERT INTO notifications (user_id, type, message)
SELECT u.id, 'APPLICATION_STATUS', 'Your application for Junior Java Developer was shortlisted.'
FROM users u WHERE u.email = 'student1@placemate.test';
