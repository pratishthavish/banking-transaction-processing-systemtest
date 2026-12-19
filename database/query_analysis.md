SQL Query Performance Analysis



1\. Overview



This document records PostgreSQL query performance using EXPLAIN (ANALYZE, BUFFERS) on the banking\_db database.



Three reporting queries were analyzed:



Top 10 accounts by transaction volume.



Failed and rejected transactions grouped by reason.



Daily successful transaction amount by type.



2\. Query 1 - Top 10 Accounts by Transaction Volume



Execution time: 534.336 ms



Buffers: 8,246 shared buffer hits.



Execution plan observations:



PostgreSQL used parallel index-only scans on idx\_transaction\_source and idx\_transaction\_destination.



Primary key index scans were used to retrieve account and customer details.



Hash aggregation calculated transaction counts.



A top-N heapsort selected the 10 highest-volume accounts.



Two parallel workers were launched.



Analysis:



The existing source and destination account indexes help PostgreSQL efficiently retrieve account transaction references. Parallel execution and top-N sorting help process the large transaction dataset.



3\. Query 2 - Failed and Rejected Transactions



Before optimization



Execution time: 199.102 ms



Buffers: 6,890 shared buffer hits and 17,895 reads.



Execution plan observations:



PostgreSQL used a parallel sequential scan on transaction\_audit.



A large number of rows were filtered out because only FAILED and REJECTED outcomes were required.



The query grouped matching records by outcome and reason.



Optimization applied:



A partial index was created:



CREATE INDEX idx\_audit\_failed\_rejected

ON transaction\_audit(outcome, reason)

WHERE outcome IN ('FAILED', 'REJECTED');



After optimization



Execution time: 0.312 ms



Buffers: 9 shared buffer hits and 8 reads.



Execution plan observations:



PostgreSQL used an Index Only Scan.



The new partial index contained the relevant FAILED and REJECTED records.



GroupAggregate processed the matching records.



Only 381 matching rows were scanned.



Performance improvement:



The execution time decreased from 199.102 ms to 0.312 ms, approximately a 638x improvement.



Analysis:



The partial index significantly reduced the amount of data PostgreSQL needed to scan. It is particularly useful because failed and rejected transactions represent a small fraction of the complete audit table.



4\. Query 3 - Daily Successful Transaction Amount by Type



Execution time: 2,981.813 ms



Buffers: 3,772 shared buffer hits and 33,124 reads.



Execution plan observations:



PostgreSQL used a sequential scan on bank\_transaction.



Approximately 1,659,272 successful transactions were processed.



Only 381 records were filtered out.



Hash aggregation grouped transactions by date and type.



The query produced 27 grouped rows.



Analysis:



Almost all transaction records were successful. Therefore, a sequential scan was reasonable because the query needed to process nearly the entire table. The existing status index would provide limited benefit for this query because SUCCESS records represent approximately 99.98% of the table.



5\. Summary of Results



Query



Execution time



Main execution strategy



Top 10 accounts



534.336 ms



Parallel index-only scans



Failed/rejected before optimization



199.102 ms



Parallel sequential scan



Failed/rejected after optimization



0.312 ms



Index-only scan



Daily successful amounts



2,981.813 ms



Sequential scan and hash aggregate



6\. Conclusion



The analysis demonstrates that appropriate indexing can significantly improve reporting query performance.



The partial index on transaction\_audit(outcome, reason) reduced the failed/rejected report execution time by approximately 638 times.



The top-10 report benefits from existing source and destination account indexes. The daily successful transaction report processes almost the entire transaction table, making a sequential scan reasonable for the current data distribution.



These results were measured on the current local PostgreSQL database. Execution times may vary depending on hardware, cache state, and database size.
