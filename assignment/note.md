# Assignment 2: Spring Boot Secured Web Application

* Follow lab 1 - 9 below. Also add following exception handlers and logs to improve code and security.
 * Change the catch clauses in the JwtUtil, JwtAuthFilterl class to use exception handlers in the GlobalExceptionHandler class as well.
 * Add logs for access control (authorization) - here, we need to log the roles of the person who is signing in.
 * (Optional) Refactor the AuthenticationController and UserService class to throw the name EntityExistsException when trying to create a user with an existing username. It will make our code cleaner.

Submit your code here via GitHub link or .zip files.

Auth: Lab 1,2,3 
Input Validation, Error Handling, Logging, Pagination, DB Encryption: Lab 4,5,6,7
Frontend: Lab 8,9