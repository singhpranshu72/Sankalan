package com.playground.config;

import com.playground.model.CodingProblem;
import com.playground.repository.CodingProblemRepository;
import com.playground.model.Difficulty;
import com.playground.model.TestCase;
import com.playground.repository.TestCaseRepository;
import com.playground.model.McqQuestion;
import com.playground.repository.McqQuestionRepository;
import com.playground.model.Subject;
import com.playground.repository.SubjectRepository;
import com.playground.model.SubjectType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Fills an empty database with a few sample subjects, questions and problems. */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final SubjectRepository subjects;
    private final McqQuestionRepository questions;
    private final CodingProblemRepository problems;
    private final TestCaseRepository testCases;

    public DataSeeder(SubjectRepository subjects, McqQuestionRepository questions,
                      CodingProblemRepository problems, TestCaseRepository testCases) {
        this.subjects = subjects;
        this.questions = questions;
        this.problems = problems;
        this.testCases = testCases;
    }


    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (subjects.count() > 0) {
            return;
        }
        log.info("Empty database: seeding sample subjects, questions and problems");
        seedMcq();
        seedCoding();
    }

    // ---------------- MCQ ----------------

    private void seedMcq() {
        Subject ds = mcqSubject("Data Structures", "Arrays, stacks, queues, trees, graphs and complexity.");
        q(ds, "Which data structure works on the LIFO principle?",
                List.of("Queue", "Stack", "Linked List", "Tree"), 1, "A stack removes the most recently added element first.");
        q(ds, "What is the worst-case time complexity of binary search on a sorted array of n elements?",
                List.of("O(n)", "O(n log n)", "O(log n)", "O(1)"), 2, "Each step halves the search space.");
        q(ds, "Which traversal of a binary search tree visits the keys in sorted order?",
                List.of("Pre-order", "Post-order", "Level-order", "In-order"), 3, null);
        q(ds, "Which data structure is typically used for Breadth First Search of a graph?",
                List.of("Stack", "Queue", "Heap", "Hash table"), 1, null);
        q(ds, "The maximum number of nodes in a binary tree of height h (root at height 0) is:",
                List.of("2^h", "2^(h+1) - 1", "2h + 1", "h^2"), 1, null);

        Subject db = mcqSubject("DBMS", "Relational model, SQL, normalization and transactions.");
        q(db, "Which SQL command is used to remove all rows from a table but keep its structure?",
                List.of("DROP", "DELETE TABLE", "TRUNCATE", "REMOVE"), 2, null);
        q(db, "A relation is in 2NF if it is in 1NF and:",
                List.of("It has no transitive dependency", "Every non-key attribute is fully functionally dependent on the primary key",
                        "It has no multivalued dependency", "All attributes are atomic"), 1, null);
        q(db, "Which property of a transaction ensures that either all of its operations happen or none do?",
                List.of("Atomicity", "Consistency", "Isolation", "Durability"), 0, null);
        q(db, "Which key uniquely identifies a row and cannot be NULL?",
                List.of("Foreign key", "Candidate key", "Primary key", "Composite key"), 2, null);

        Subject os = mcqSubject("Operating Systems", "Processes, scheduling, memory management and deadlocks.");
        q(os, "Which scheduling algorithm can cause starvation of long processes?",
                List.of("FCFS", "Round Robin", "Shortest Job First", "None of these"), 2, "Short jobs keep jumping ahead of long ones.");
        q(os, "Which of the following is NOT a necessary condition for deadlock?",
                List.of("Mutual exclusion", "Hold and wait", "Preemption", "Circular wait"), 2,
                "The condition is NO preemption.");
        q(os, "Thrashing occurs when:",
                List.of("The CPU is idle", "The system spends more time paging than executing",
                        "A process is in an infinite loop", "Too many files are open"), 1, null);
        q(os, "Which memory allocation technique suffers from external fragmentation?",
                List.of("Paging", "Segmentation", "Both", "Neither"), 1, null);

        Subject cn = mcqSubject("Computer Networks", "OSI/TCP-IP models, protocols, addressing and routing.");
        q(cn, "At which OSI layer does a router primarily operate?",
                List.of("Data Link", "Network", "Transport", "Session"), 1, null);
        q(cn, "Which protocol is connection-oriented?",
                List.of("UDP", "IP", "TCP", "ICMP"), 2, null);
        q(cn, "What is the default port number for HTTPS?",
                List.of("80", "21", "443", "8080"), 2, null);
        q(cn, "How many bits are in an IPv4 address?",
                List.of("16", "32", "64", "128"), 1, null);

        Subject java = mcqSubject("Java Programming", "Core Java: OOP, collections, exceptions and the JVM.");
        q(java, "Which keyword prevents a method from being overridden?",
                List.of("static", "final", "private", "abstract"), 1, null);
        q(java, "Which collection does NOT allow duplicate elements?",
                List.of("ArrayList", "LinkedList", "HashSet", "Vector"), 2, null);
        q(java, "What is the default value of an int instance variable?",
                List.of("null", "0", "undefined", "-1"), 1, null);
        q(java, "Which of these is a checked exception?",
                List.of("NullPointerException", "ArithmeticException", "IOException", "ArrayIndexOutOfBoundsException"), 2, null);
    }

    private Subject mcqSubject(String name, String description) {
        return subjects.save(new Subject(name, description, SubjectType.MCQ));
    }

    private void q(Subject s, String text, List<String> options, int correct, String explanation) {
        McqQuestion q = new McqQuestion(s);
        q.update(text, options.get(0), options.get(1), options.get(2), options.get(3), correct, explanation);
        questions.save(q);
    }

    // ---------------- Coding ----------------

    private void seedCoding() {
        Subject basics = subjects.save(new Subject("Basics", "Input/output, arithmetic and conditionals.", SubjectType.CODING));
        problem(basics, "Sum of Two Numbers", Difficulty.EASY, """
                        Read two integers A and B and print their sum.

                        Input: a single line with two integers A and B (-10^9 <= A, B <= 10^9).
                        Output: print A + B.""",
                new String[][]{{"3 5", "8", "s"}, {"-4 10", "6", "s"}, {"1000000000 1000000000", "2000000000", ""}, {"0 0", "0", ""}});
        problem(basics, "Even or Odd", Difficulty.EASY, """
                        Read an integer N and print "Even" if it is even, otherwise print "Odd".

                        Input: a single integer N (-10^9 <= N <= 10^9).
                        Output: Even or Odd.""",
                new String[][]{{"4", "Even", "s"}, {"7", "Odd", "s"}, {"0", "Even", ""}, {"-3", "Odd", ""}});
        problem(basics, "FizzBuzz", Difficulty.EASY, """
                        Print the numbers from 1 to N, one per line. For multiples of 3 print "Fizz" instead,
                        for multiples of 5 print "Buzz", and for multiples of both print "FizzBuzz".

                        Input: a single integer N (1 <= N <= 1000).""",
                new String[][]{{"5", "1\n2\nFizz\n4\nBuzz", "s"},
                        {"15", "1\n2\nFizz\n4\nBuzz\nFizz\n7\n8\nFizz\nBuzz\n11\nFizz\n13\n14\nFizzBuzz", ""},
                        {"1", "1", ""}});

        Subject arrays = subjects.save(new Subject("Arrays", "Traversal, searching and prefix techniques.", SubjectType.CODING));
        problem(arrays, "Maximum Element", Difficulty.EASY, """
                        Given N integers, print the largest one.

                        Input: the first line contains N (1 <= N <= 10^5). The second line contains N integers.
                        Output: the maximum element.""",
                new String[][]{{"5\n3 9 2 7 4", "9", "s"}, {"3\n-5 -2 -9", "-2", "s"}, {"1\n42", "42", ""}});
        problem(arrays, "Second Largest Distinct", Difficulty.MEDIUM, """
                        Given N integers, print the second largest DISTINCT value. If it does not exist, print -1.

                        Input: the first line contains N (1 <= N <= 10^5). The second line contains N integers (0 <= a[i] <= 10^9).
                        Output: the second largest distinct value, or -1.""",
                new String[][]{{"5\n4 1 4 3 2", "3", "s"}, {"3\n7 7 7", "-1", "s"}, {"2\n10 20", "10", ""}, {"1\n5", "-1", ""}});

        Subject strings = subjects.save(new Subject("Strings", "Manipulation, palindromes and counting.", SubjectType.CODING));
        problem(strings, "Reverse a String", Difficulty.EASY, """
                        Read a single word S and print it reversed.

                        Input: a single word S (1 <= |S| <= 1000, no spaces).""",
                new String[][]{{"hello", "olleh", "s"}, {"abc", "cba", ""}, {"a", "a", ""}});
        problem(strings, "Palindrome Check", Difficulty.EASY, """
                        Read a word S (lowercase letters only) and print "YES" if it is a palindrome, otherwise "NO".""",
                new String[][]{{"madam", "YES", "s"}, {"hello", "NO", "s"}, {"abba", "YES", ""}, {"ab", "NO", ""}});
        problem(strings, "Count Vowels", Difficulty.EASY, """
                        Read a line of text and print how many vowels (a, e, i, o, u, upper or lower case) it contains.""",
                new String[][]{{"Hello World", "3", "s"}, {"rhythm", "0", ""}, {"AEIOU aeiou", "10", ""}});
    }

    /** Each test row is {input, expectedOutput, "s" if sample}. */
    private void problem(Subject s, String title, Difficulty d, String description, String[][] tests) {
        CodingProblem p = new CodingProblem(s);
        p.update(title, description.strip(), d);
        problems.save(p);
        List<TestCase> list = new ArrayList<>();
        for (String[] t : tests) {
            list.add(new TestCase(p, t[0], t[1], "s".equals(t[2])));
        }
        testCases.saveAll(list);
    }
}
