# Local HTTP comparison

Run `bash benchmarks/compare.sh` from a clean full clone (Bash, Git, tar, JDK 17, Maven 3.9+, Docker, curl, Python 3.10+ and free port 18481). The script builds both versions, starts a temporary PostgreSQL 15.12 container and applies Flyway migrations. It compares 21ddd81c5f2dd54ef0a98f19495a037ce32e20f6 against the current checkout sequentially on the same synthetic rows. It stops the container on exit and leaves CSV samples and server logs in the printed temporary directory.

The public list contains 100 events, six with one participant each. The new query projects the response using a left join so empty events remain visible. This does not benchmark authentication or concurrent enrollment.

Each scenario uses one HTTP client on localhost, 20 warmups and 300 timed responses including body transfer. CSV columns are request and milliseconds without a header. P95 is sorted sample 285. Compare multiple runs on idle hardware. These are not production throughput estimates.
