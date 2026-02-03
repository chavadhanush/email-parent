# 📧 Email Marketing Application - Complete Project Documentation

## 🎯 **MAIN GOAL** --- .\bin\windows\kafka-server-start.bat .\config\server.properties

**Primary Objective:** Build a robust, scalable application to send **100,000 promotional emails** to recipients via **AWS SES** without causing errors, with automatic retry functionality, rate limiting, idempotency, and reputation protection.

**Key Requirements:**

- Send bulk promotional emails (target: 100,000 emails)
- Zero-error tolerance with automatic retry mechanism
- Scalable architecture to handle high volume
- Database-driven recipient management
- Asynchronous processing for better performance

---

## 🏗️ **ARCHITECTURE OVERVIEW**

This project follows a **microservices architecture** with **event-driven design** using Apache Kafka. The architecture is divided into three main modules:

```
┌─────────────────────────────────────────────────────────────┐
│                    EMAIL PARENT PROJECT                     │
│                  (Maven Multi-Module Project)               │
└─────────────────────────────────────────────────────────────┘
                            │
        ┌───────────────────┼───────────────────┐
        │                   │                   │
        ▼                   ▼                   ▼
┌──────────────┐   ┌──────────────┐   ┌──────────────┐
│ email-common │   │   Producer   │   │   Consumer   │
│   (Shared    │   │   Service    │   │   Service    │
│    DTOs)     │   │              │   │              │
└──────────────┘   └──────────────┘   └──────────────┘
                           │                   │
                           │                   │
                    ┌──────▼──────┐    ┌──────▼──────┐
                    │   Kafka     │    │   Email     │
                    │   Topic     │    │   Sending   │
                    │ "email-     │    │   (SES)     │
                    │  events"    │    │             │
                    └─────────────┘    └─────────────┘
```

### **Why This Architecture?**

1. **Separation of Concerns:** Producer handles data retrieval and message publishing, Consumer handles email sending
2. **Scalability:** Can scale producer and consumer independently
3. **Fault Tolerance:** If consumer fails, messages remain in Kafka queue
4. **Asynchronous Processing:** Non-blocking email sending
5. **Retry Mechanism:** Built-in retry logic in consumer service

---

## 📁 **PROJECT STRUCTURE & FILE-BY-FILE EXPLANATION**

### **Root Level**

#### **`pom.xml`** (Parent POM)

**Purpose:** Maven parent POM that manages all child modules and dependency versions centrally.

**What it does:**

- Defines three modules: `email-common`, `email-producer-service`, `email-consumer-service`
- Manages Spring Boot version (3.2.5)
- Manages AWS SDK version (2.25.60) - **Configured for AWS SES (SES is the only provider)**
- Sets Java version to 17
- Configures Maven compiler plugin

**Why it's needed:**

- Centralized dependency management prevents version conflicts
- Ensures all modules use compatible library versions
- Simplifies maintenance

---

### **Module 1: `email-common`**

**Purpose:** Shared library containing common Data Transfer Objects (DTOs) used by both producer and consumer services.

#### **`pom.xml`**

**Purpose:** Defines the common module as a JAR library.

**Dependencies:**

- Lombok: For reducing boilerplate code (getters, setters, etc.)

#### **`src/main/java/com/ltp/email/common/dto/EmailEvent.java`**

**Purpose:** Data Transfer Object that represents an email message.

**Fields:**

- `to`: Recipient email address
- `subject`: Email subject line
- `body`: Email body content

**Why it exists:**

- Shared between producer and consumer services
- Ensures consistent data structure when messages are serialized/deserialized in Kafka
- Prevents tight coupling between services

**Usage:** This object is serialized to JSON and sent through Kafka topic "email-events"

---

### **Module 2: `email-producer-service`**

**Purpose:** Service responsible for retrieving users from database and publishing email events to Kafka.

#### **`pom.xml`**

**Dependencies:**

- `email-common`: For EmailEvent DTO
- Spring Boot Web: For REST API endpoints
- Spring Kafka: For Kafka producer functionality
- Spring Data JPA: For database operations
- MySQL Connector: For MySQL database connectivity
- Lombok: For code simplification

#### **`src/main/java/com/ltp/emailproducerservice/EmailProducerServiceApplication.java`**

**Purpose:** Main Spring Boot application class that starts the producer service.

**Key Features:**

- `@SpringBootApplication`: Enables auto-configuration
- `@EnableScheduling`: Enables scheduled tasks (for batch email sending)

**Port:** Runs on port 8888 (configured in application.properties)

#### **`src/main/java/com/ltp/emailproducerservice/entity/User.java`**

**Purpose:** JPA Entity representing a user in the database.

**Fields:**

- `id`: Primary key (auto-generated)
- `email`: User's email address
- `active`: Boolean flag to filter active users only

**Table:** Maps to `users` table in MySQL database

**Why it exists:**

- Represents recipients stored in database
- Allows filtering active users only (for targeted campaigns)

#### **`src/main/java/com/ltp/emailproducerservice/repo/UserRepository.java`**

**Purpose:** Spring Data JPA repository interface for User entity.

**Methods:**

- `findByActiveTrue()`: Custom query method to fetch only active users

**Why it exists:**

- Provides database access without writing SQL queries
- Spring Data JPA automatically implements this interface

#### **`src/main/java/com/ltp/emailproducerservice/service/EmailService.java`**

**Purpose:** Business logic service that retrieves users and triggers email sending using **Strategy Design Pattern**.

**Key Functionality:**

- `sendPromotionalEmails()`: Sends promotional emails using strategy pattern
- `sendOtpEmails(String otpCode)`: Sends OTP emails using strategy pattern
- `sendRegistrationThanksEmails(String userName)`: Sends registration thanks emails using strategy pattern
- `sendEmailsByType(EmailType emailType, String... params)`: **Generic method** that works with any email type via `EmailTemplateRegistry` and strategy

**Strategy Pattern Implementation:**

- Uses `EmailTemplateRegistry` to get the correct `EmailTemplateStrategy` for each `EmailType`
- Each email type has its own strategy class: `PromotionalEmailTemplate`, `OtpEmailTemplate`, `RegistrationThanksEmailTemplate`
- **Extensible**: Adding new email types (e.g., PASSWORD_RESET, INVOICE) only requires:
  1. Adding enum value to `EmailType`
  2. Creating a new strategy class implementing `EmailTemplateStrategy` and annotating with `@Component`
  3. No changes needed to `EmailService`, `EmailController`, or `EmailTemplateRegistry`

**Batch Processing:**

- Processes users in batches to avoid memory issues
- Batch size configured via `email.batch-size` property (default: 500)

**Why batch processing?**

- Prevents loading 100,000 users into memory at once
- Better performance and resource management
- Allows gradual processing

**Why Strategy Pattern?**

- **Open/Closed Principle**: Open for extension (new strategies), closed for modification
- **Single Responsibility**: Each strategy handles one email type
- **Easy Maintenance**: Change one strategy without affecting others
- **Future-Proof**: Add new email types by adding new strategy classes

#### **`src/main/java/com/ltp/emailproducerservice/service/EmailProducerService.java`**

**Purpose:** Service that publishes email events to Kafka topic.

**Key Functionality:**

- `publishEmail(String to, String subject, String body)`:
  - Creates EmailEvent object
  - Sends event to Kafka topic "email-events"

**Why separate service?**

- Single Responsibility Principle
- Easy to test and mock
- Reusable across different parts of application

#### **`src/main/java/com/ltp/emailproducerservice/config/KafkaProducerConfig.java`**

**Purpose:** Configuration class for Kafka producer.

**Configuration:**

- Bootstrap servers: `localhost:9092`
- Key serializer: String
- Value serializer: JSON (for EmailEvent objects)

**Why it exists:**

- Centralized Kafka configuration
- Ensures proper serialization of EmailEvent objects
- Can be easily modified for different Kafka clusters

#### **`src/main/java/com/ltp/emailproducerservice/controller/EmailController.java`**

**Purpose:** REST API controller for triggering different types of email campaigns using strategy pattern.

**Endpoints:**

- `POST /emails/send-promotions`: Triggers promotional email sending
- `POST /emails/send-otp?otpCode=123456`: Triggers OTP email sending
- `POST /emails/send-registration-thanks?userName=John`: Triggers registration thanks email sending

**Usage:**

```bash
# Promotional emails
curl -X POST http://localhost:8888/emails/send-promotions

# OTP emails
curl -X POST "http://localhost:8888/emails/send-otp?otpCode=123456"

# Registration thanks emails
curl -X POST "http://localhost:8888/emails/send-registration-thanks?userName=John"
```

**Why it exists:**

- Provides manual trigger option for different email types
- Uses strategy pattern internally - easy to add new endpoints
- Useful for testing and on-demand campaigns
- Can be called from external systems

#### **`src/main/java/com/ltp/emailproducerservice/controller/ExcelUploadController.java`**

**Purpose:** REST API controller for uploading Excel files containing email addresses.

**Endpoints:**

- `POST /excel/upload`: Uploads Excel file (.xlsx or .xls) and extracts emails to database
- `GET /excel/health`: Health check endpoint

**Usage:**

```bash
curl -X POST -F "file=@emails.xlsx" http://localhost:8888/excel/upload
```

**Features:**

- Supports both .xlsx and .xls formats
- Automatic email column detection (looks for "email" or "e-mail" header)
- Batch processing with configurable batch size
- Comprehensive error handling - continues processing even if errors occur
- Duplicate detection (both in file and database)
- Email validation
- Detailed error reporting per row

**Why it exists:**

- Allows bulk import of email addresses from Excel files
- Reduces manual data entry
- Handles large files efficiently with batch processing
- Provides detailed feedback on processing results

#### **`src/main/java/com/ltp/emailproducerservice/service/ExcelUploadService.java`**

**Purpose:** Service that processes Excel files, extracts emails, and stores them in database with comprehensive error handling.

**Key Functionality:**

- `processExcelFile(MultipartFile file)`:
  - Validates file format and size
  - Extracts emails from Excel sheet
  - Validates email format
  - Checks for duplicates (in file and database)
  - Saves emails in batches
  - Continues processing even if errors occur at any row
  - Returns detailed response with success/failure counts and error details

**Error Handling:**

- **File-level errors:** Invalid format, empty file, size exceeded
- **Row-level errors:** Invalid email format, duplicate emails, database errors
- **Batch-level errors:** Database save failures for batches
- **Graceful degradation:** If error occurs at row 50, processing continues for remaining rows

**Why it exists:**

- Centralized Excel processing logic
- Robust error handling ensures maximum data import success
- Batch processing prevents memory issues with large files
- Detailed error reporting helps identify problematic data

#### **`src/main/java/com/ltp/emailproducerservice/entity/ExcelUploadRecord.java`**

**Purpose:** JPA Entity for tracking Excel file uploads and their processing results.

**Fields:**

- `id`: Primary key
- `fileName`: Name of uploaded file
- `fileSize`: Size of file in bytes
- `totalRowsProcessed`: Total number of rows processed
- `successfulEmails`: Number of emails successfully saved
- `failedEmails`: Number of emails that failed to save
- `duplicateEmails`: Number of duplicate emails skipped
- `status`: Processing status (COMPLETED, PARTIAL_SUCCESS, FAILED)
- `errorSummary`: Summary of errors encountered
- `uploadedBy`: User who uploaded the file (optional)
- `createdAt`: Timestamp of upload

**Table:** Maps to `excel_upload_records` table

**Why it exists:**

- Audit trail of all Excel uploads
- Track processing statistics
- Identify problematic uploads
- Historical record of data imports

#### **`src/main/java/com/ltp/emailproducerservice/dto/ExcelUploadResponse.java`**

**Purpose:** Data Transfer Object for Excel upload API responses.

**Fields:**

- `success`: Whether upload was successful (at least one email saved)
- `message`: Human-readable message
- `totalRowsProcessed`: Total rows processed
- `successfulEmails`: Number of emails successfully saved
- `failedEmails`: Number of emails that failed
- `duplicateEmails`: Number of duplicates skipped
- `uploadRecordId`: ID of upload record in database
- `errors`: List of detailed errors (if any)
- `fileName`: Name of uploaded file

**Why it exists:**

- Provides comprehensive feedback to API consumers
- Helps identify which rows had errors
- Enables frontend to display detailed results

#### **`src/main/java/com/ltp/emailproducerservice/dto/ExcelUploadError.java`**

**Purpose:** Data Transfer Object for individual error details.

**Fields:**

- `rowNumber`: Row number in Excel file where error occurred
- `email`: Email address that caused error (if available)
- `errorMessage`: Detailed error message
- `errorType`: Type of error (VALIDATION_ERROR, DUPLICATE, DATABASE_ERROR, INVALID_FORMAT, PROCESSING_ERROR)

**Why it exists:**

- Provides detailed error information per row
- Helps users identify and fix problematic data
- Enables better error reporting

#### **`src/main/java/com/ltp/emailproducerservice/factory/EmailTemplateStrategy.java`**

**Purpose:** Strategy interface for creating email templates (Strategy Design Pattern).

**Key Methods:**

- `getType()`: Returns the `EmailType` this strategy handles
- `subject(String... params)`: Creates email subject
- `body(String... params)`: Creates email body (HTML or plain text)
- `isHtml()`: Returns whether this strategy produces HTML emails

**Why Strategy Pattern?**

- **Extensibility**: Add new email types by adding new strategy classes
- **Single Responsibility**: Each strategy handles one email type
- **Testability**: Easy to mock and test strategies independently
- **Auto-registration**: All `@Component` strategies are auto-discovered by `EmailTemplateRegistry`

#### **`src/main/java/com/ltp/emailproducerservice/factory/EmailTemplateRegistry.java`**

**Purpose:** Registry that holds all `EmailTemplateStrategy` implementations and returns the correct strategy for each `EmailType`.

**How it works:**

- Spring injects all beans implementing `EmailTemplateStrategy` (e.g., `PromotionalEmailTemplate`, `OtpEmailTemplate`, `RegistrationThanksEmailTemplate`)
- Registry builds a map `EmailType` → strategy
- `getStrategy(EmailType type)` returns the strategy for that type
- **No manual registration**: New strategy classes are auto-discovered when annotated with `@Component`

#### **Strategy implementations**

1. **`PromotionalEmailTemplate`**: 
   - Full-width clickable image
   - Configurable image URL and redirect URL via `email.promotional.image-url`, `email.promotional.redirect-url`
   - Template: `templates/disa_whatsapp_email.html`

2. **`OtpEmailTemplate`**: 
   - HTML with OTP code
   - Subject from `email.otp.subject`

3. **`RegistrationThanksEmailTemplate`**: 
   - Welcome message, optional user name
   - Subject from `email.registration.subject`

**How to Add New Email Type:**

1. Add enum value to `EmailType` (e.g., `PASSWORD_RESET`)
2. Create a new class implementing `EmailTemplateStrategy`, annotate with `@Component`
3. Implement `getType()`, `subject()`, `body()`, `isHtml()`
4. **No changes needed** to `EmailService`, `EmailController`, or `EmailTemplateRegistry`!

#### **`src/main/java/com/ltp/emailproducerservice/enums/EmailType.java`**

**Purpose:** Enum defining all supported email types.

**Current Types:**

- `PROMOTIONAL`: Marketing/promotional emails
- `OTP`: One-time password emails
- `REGISTRATION_THANKS`: Welcome emails after registration

**Why enum?**

- Type-safe: Compiler catches typos
- Easy to extend: Just add new value
- Used by strategy registry to select the correct template strategy

#### **`src/main/java/com/ltp/emailproducerservice/constants/ErrorMessages.java`**

**Purpose:** Centralized error message constants for consistent error handling.

**Why it exists:**

- **No hardcoded strings**: All error messages in one place
- **Easy maintenance**: Change message once, updates everywhere
- **Consistency**: Same error message format across application
- **Internationalization ready**: Can be replaced with message bundles later

**Categories:**

- File Upload Errors
- Email Validation Errors
- Processing Errors
- General Errors

#### **`src/main/java/com/ltp/emailproducerservice/enums/EmailType.java`**

**Purpose:** Enum defining all supported email types in the system.

**Values:**

- `PROMOTIONAL`: Marketing/promotional emails with clickable images
- `OTP`: One-time password verification emails
- `REGISTRATION_THANKS`: Welcome emails after user registration

**Why it exists:**

- Type-safe way to specify email types
- Prevents typos and invalid email types
- Makes code more readable and maintainable
- Easy to extend with new email types

**Future Extensions:**

To add a new email type (e.g., `PASSWORD_RESET`):
1. Add `PASSWORD_RESET` to this enum
2. Create a new class implementing `EmailTemplateStrategy` with `@Component`
3. No other code changes needed!

#### **`src/main/java/com/ltp/emailproducerservice/constants/ErrorMessages.java`**

**Purpose:** Centralized error message constants for the entire application.

**Why it exists:**

- **Consistency**: Same error messages across the application
- **Maintainability**: Change error message in one place, updates everywhere
- **No Magic Strings**: Prevents typos and hardcoded error messages
- **Internationalization Ready**: Easy to replace with i18n keys later

**Error Categories:**

- File Upload Errors: `FILE_EMPTY_OR_NULL`, `INVALID_FILE_FORMAT`, `FILE_SIZE_EXCEEDED`
- Email Validation Errors: `INVALID_EMAIL_FORMAT`, `DUPLICATE_EMAIL_IN_FILE`, `DUPLICATE_EMAIL_IN_DB`
- Processing Errors: `PROCESSING_ERROR`, `DATABASE_ERROR`
- General Errors: `UNEXPECTED_ERROR`, `VALIDATION_ERROR`

**Usage:**

```java
throw new InvalidFileException(ErrorMessages.FILE_EMPTY_OR_NULL, fileName);
```

#### **`src/main/java/com/ltp/emailproducerservice/scheduler/EmailBatchScheduler.java`**

**Purpose:** Scheduled task that automatically sends promotional emails.

**Current Configuration:**

- Runs every 60 seconds (`@Scheduled(fixedRate = 60000)`)
- Commented out: Daily at 9 AM (`@Scheduled(cron = "0 0 9 * * ?")`)

**Why it exists:**

- Automated email campaigns
- No manual intervention needed
- Can be configured for different schedules
- Uses strategy pattern internally

#### **`src/main/java/com/ltp/emailproducerservice/dto/EmailRequest.java`**

**Purpose:** Currently empty DTO (placeholder for future use).

**Potential Use:** Could be used for accepting email requests via REST API with custom subject/body.

#### **`src/main/resources/application.properties`**

**Purpose:** Configuration file for producer service.

**Key Configurations:**

- **Application Name:** `email-producer-service`
- **Server Port:** 8888
- **Kafka:** Bootstrap server, serializers, topic settings
- **Database:** MySQL connection (localhost:3306/emails)
- **Batch Size:** 500 users per batch
- **Email Templates (Strategy Pattern):**
  - `email.promotional.subject`: Subject for promotional emails
  - `email.promotional.image-url`: URL of promotional image (hosted on S3/CDN)
  - `email.promotional.redirect-url`: URL to redirect when image is clicked
  - `email.otp.subject`: Subject for OTP emails
  - `email.registration.subject`: Subject for registration thanks emails
- **Excel Upload:**
  - `excel.upload.batch-size`: 100 emails per batch
  - `excel.upload.email-column-index`: Default column index (0 = first column)
  - `excel.upload.default-active`: Default active status for imported users (true)

**Why these settings:**

- Batch size of 500 prevents memory overflow
- Excel batch size of 100 balances performance and error isolation
- Kafka configuration ensures reliable message delivery
- Database settings connect to MySQL for user retrieval
- Email template URLs are configurable (no hardcoded paths) for easy environment changes

---

### **Module 3: `email-consumer-service`**

**Purpose:** Service that consumes email events from Kafka and sends actual emails, hardened for AWS SES rate limits, idempotency, and reputation protection.

#### **`pom.xml`**

**Dependencies (updated):**

- `email-common`: For EmailEvent DTO (now includes `campaignId`)
- Spring Boot Web: For REST API (if needed)
- Spring Kafka: For Kafka consumer functionality
- **AWS SDK SES:** For sending emails via AWS SES (kept as the only provider)
- Spring Data JPA: For saving dispatch state and failed emails
- MySQL Connector: For database connectivity
- Lombok: For code simplification

#### **`src/main/java/com/ltp/emailconsumerservice/EmailConsumerServiceApplication.java`**

**Purpose:** Main Spring Boot application class that starts the consumer service.

**Port:** Runs on port 8081 (configured in application.properties)

#### **`src/main/java/com/ltp/emailconsumerservice/service/EmailConsumerService.java`**

**Purpose:** Core service that consumes email events, enforces SES rate limits, and classifies errors for safe retry.

**Key Functionality (updated):**

- `@KafkaListener`: Listens to "email-events" topic
- **Idempotency:** Skips if dispatch already `SENT` (campaignId + email uniqueness)
- **Retry Logic:** Retries only on throttling/timeouts/5xx; exponential-ish backoff
- **Error Classification:** Marks INVALID_EMAIL, BOUNCED, SPAM/COMPLAINT as terminal (no retry)
- **Throttling:** Per-second cap (`aws.ses.max-send-rate-per-second`)
- **Reputation Guard:** Halts campaign if bounce >5% or complaints >0.1% (configurable)
- **Failure Persistence:** Saves terminal failures to `failed_emails` and updates dispatch status/reason
- **DB Insertion (createDispatch):** When creating a new `EmailDispatch` row (e.g. if not found by campaign+email), the consumer sets `isHtml` from `EmailEvent.isHtml()`, and `retryCount` to 0, so the row is persisted correctly and SES sends HTML vs plain text as intended.

#### **`src/main/java/com/ltp/emailconsumerservice/config/KafkaConsumerConfig.java`**

**Purpose:** Configuration class for Kafka consumer.

**Configuration:**

- Bootstrap servers: `localhost:9092`
- Group ID: `email-group`
- Key deserializer: String
- Value deserializer: JSON (for EmailEvent objects)
- **Concurrency: 3** - Processes 3 messages in parallel

**Why concurrency?**

- Increases throughput
- Multiple emails can be sent simultaneously
- Better resource utilization

#### **`src/main/java/com/ltp/emailconsumerservice/config/SesConfig.java`**

**Purpose:** Configuration for AWS SES client.

**Current Configuration (updated):**

- Region externalized (`aws.ses.region`, default `ap-south-1`)
- Creates `SesClient` bean

**Why it exists:**

- Centralized SES configuration with environment-driven region/source

#### **`src/main/java/com/ltp/emailconsumerservice/entity/FailedEmail.java`**

**Purpose:** JPA Entity for tracking failed email attempts.

**Fields:**

- `id`: Primary key
- `email`: Recipient email address
- `reason`: Failure reason
- `retryCount`: Number of retry attempts made

**Table:** Maps to `failed_emails` table

**Why it exists:**

- Audit trail of failed emails
- Can be used for manual retry later
- Helps identify problematic email addresses

#### **`src/main/java/com/ltp/emailconsumerservice/repo/FailedEmailRepository.java`**

**Purpose:** Spring Data JPA repository for FailedEmail entity.

**Why it exists:**

- Provides database access for saving failed emails
- Can be extended with custom queries for retry logic

#### **`src/main/resources/application.properties`**

**Purpose:** Configuration file for consumer service.

**Key Configurations:**

- **Application Name:** `email-consumer-service`
- **Server Port:** 8081
- **Kafka:** Consumer configuration, deserializers, trusted packages
- **Database:** MySQL connection (same database as producer)

**Important Settings:**

- `spring.kafka.consumer.auto-offset-reset=earliest`: Starts from beginning if no offset exists
- `spring.kafka.consumer.properties.spring.json.trusted.packages`: Security setting for deserialization
- `spring.jpa.show-sql=true`: Shows SQL queries (useful for debugging)

---

## 📋 **METHODS REFERENCE (ALL FILES, ALL METHODS)**

This section documents every Java class and every method in the project after the **Strategy Pattern** upgrade: what each method does, where it is used, why it exists, and why we use it.

---

### **Module: email-common**

#### **`EmailEvent.java`** (DTO)

| Member | Type | Purpose | Usage | Why we use it |
|--------|------|---------|--------|----------------|
| `campaignId` | field | Campaign identifier for idempotency | Set by producer, read by consumer | Uniquely groups emails and enables skip-if-already-SENT |
| `to` | field | Recipient email | Set by producer, read by consumer | Carries recipient address through Kafka |
| `subject` | field | Email subject | Set by producer, read by consumer | SES message subject |
| `body` | field | Email body (HTML or text) | Set by producer, read by consumer | SES message body |
| `html` | field | Whether body is HTML | Set by producer, read by consumer | Consumer sends HTML vs plain via SES correctly |
| (getters/setters) | Lombok | Accessors for serialization | Kafka JSON, consumer code | Required for JSON (de)serialization and usage |

**Why this DTO exists:** Shared contract between producer and consumer; ensures consistent structure over Kafka and avoids coupling.

---

### **Module: email-producer-service**

#### **`EmailProducerServiceApplication.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `main(String[] args)` | Entry point | JVM startup | Boots Spring and enables scheduling for batch emails |

---

#### **`User.java`** (Entity)

| Member | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `id` | Primary key | JPA, repositories | Unique identity in `users` table |
| `email` | User email | Queries, Excel import | Recipient address storage |
| `active` | Filter flag | `findByActiveTrue()` | Send only to active users (e.g. after import) |

---

#### **`UserRepository.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `findByActiveTrue()` | Fetch all active users | `EmailService.seedPendingDispatches` | Only target active recipients for campaigns |
| `existsByEmailIgnoreCase(String email)` | Check if email exists | `ExcelUploadService.getExistingEmailsLower` fallback | Duplicate check when batch query fails |
| `findByEmailInLower(List<String> emailsLower)` | Batch lookup by lowercased email | `ExcelUploadService.getExistingEmailsLower` | Efficient duplicate check for Excel import |

---

#### **`EmailService.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `sendPromotionalEmails()` | Start promotional campaign | Controller, scheduler | Single entry for “send promotions”; delegates to strategy |
| `sendOtpEmails(String otpCode)` | Start OTP campaign | Controller | Passes OTP to OTP strategy for subject/body |
| `sendRegistrationThanksEmails(String userName)` | Start registration-thanks campaign | Controller | Passes name to registration strategy for personalization |
| `sendEmailsByType(EmailType, String... params)` | Generic campaign by type | Above three methods | One place for: get strategy → seed dispatches → claim batches → publish; **Strategy Pattern** central method |
| `seedPendingDispatches(campaignId, strategy, params)` | Create PENDING rows for all active users | `sendEmailsByType` | Pre-creates rows with subject/body from strategy; enables batch claim and idempotency |
| `claimPendingBatch(campaignId, pageRequest)` | Lock and claim next batch of PENDING | `sendEmailsByType` loop | Pessimistic lock + IN_PROGRESS; prevents double-publish and controls batch size |

**Why Strategy here:** Each email type is one strategy; adding a new type = new strategy class, no change to `EmailService`.

---

#### **`EmailProducerService.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `publishEmail(EmailDispatch dispatch)` | Send one email event to Kafka | `EmailService.sendEmailsByType` (per batch item) | Builds `EmailEvent` from dispatch (incl. `isHtml`), publishes to `email-events` with composite key for ordering |

---

#### **`KafkaProducerConfig.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `producerFactory()` | Kafka producer factory bean | Spring, `KafkaTemplate` | Configures bootstrap, String key serializer, JSON value serializer for `EmailEvent` |
| `kafkaTemplate()` | `KafkaTemplate<String, EmailEvent>` bean | `EmailProducerService` | Injected to send events to topic |

---

#### **`EmailController.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `sendPromotionalEmails()` | POST `/emails/send-promotions` | Client/scheduler | Triggers promotional campaign via strategy |
| `sendOtpEmails(@RequestParam String otpCode)` | POST `/emails/send-otp` | Client | Triggers OTP campaign with code |
| `sendRegistrationThanksEmails(@RequestParam(required=false) String userName)` | POST `/emails/send-registration-thanks` | Client | Triggers registration thanks; optional name for personalization |

**Why strategy:** Controller stays thin; each endpoint calls one `EmailService` method that uses the registry + strategy.

---

#### **`ExcelUploadController.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `uploadExcelFile(@RequestParam("file") MultipartFile file)` | POST `/excel/upload` | Client | Delegates to service, returns `ExcelUploadResponse` with success/failure/errors |
| `resolveStatus(ExcelUploadResponse)` | Map response to HTTP status | `uploadExcelFile` | OK / BAD_REQUEST / PARTIAL_CONTENT for consistent API |
| `healthCheck()` | GET `/excel/health` | Monitoring | Simple liveness check for Excel upload service |

---

#### **`ExcelUploadService.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `processExcelFile(MultipartFile file)` | Full Excel processing | `ExcelUploadController.uploadExcelFile` | Validates file, extracts emails, validates/duplicate-check, batch save, audit record, detailed response; continues on row errors |
| `validateFileOrThrow(MultipartFile)` | Validate file presence, type, size | `processExcelFile` | Fails fast with `InvalidFileException` for empty/wrong type/>10MB |
| `extractEmailsFromExcel(MultipartFile)` | Read emails from first sheet | `processExcelFile` | Uses header or configured column index; returns row number + email for error reporting |
| `createWorkbook(InputStream, String fileName)` | Create POI Workbook | `extractEmailsFromExcel` | Chooses XSSF vs HSSF by `.xlsx`/`.xls` |
| `findEmailColumnIndex(Sheet)` | Find column by header | `extractEmailsFromExcel` | Looks for "email" or "e-mail"; fallback to configured index |
| `getCellValueAsString(Cell)` | Get string from any cell type | Extract/header logic | Handles STRING, NUMERIC, BOOLEAN, FORMULA for robust parsing |
| `getExistingEmailsLower(List<String>)` | Batch DB duplicate check | `processExcelFile` | Calls `findByEmailInLower` in batches; fallback to `existsByEmailIgnoreCase` on failure |
| `saveBatch(List<RowEmail>, List<ExcelUploadError>)` | Save one batch of users | `processExcelFile` | Batch save in transaction; on failure retries per-row to isolate failing email and report errors |
| `addError(...)` | Append one error to list | Validation/save paths | Keeps row number, email, message, type for response |
| `safeMarkUploadFailed(...)` | Update upload record on fatal error | `processExcelFile` catch | Persists FAILED status and summary without masking root exception |
| `isValidEmail(String)` | Email format check | `processExcelFile` | Regex validation; rejects invalid before DB |
| `generateErrorSummary(List<ExcelUploadError>)` | Summarize errors by type | `processExcelFile` | For `ExcelUploadRecord.errorSummary` and audit |
| `buildResponseMessage(successful, failed, duplicates)` | Human-readable message | `processExcelFile` | Message in `ExcelUploadResponse` |

---

#### **`ExcelUploadRecord.java`** (Entity)

| Member/Method | Purpose | Usage | Why we use it |
|---------------|---------|--------|----------------|
| `onCreate()` | Set `createdAt` | JPA `@PrePersist` | Audit timestamp for each upload record |

(Other fields: id, fileName, fileSize, totals, status, errorSummary, uploadedBy, createdAt — used for audit and response.)

---

#### **`EmailDispatch.java`** (Entity – Producer)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `onCreate()` | Set `createdAt`/`updatedAt` | JPA `@PrePersist` | Initial timestamps |
| `onUpdate()` | Set `updatedAt` | JPA `@PreUpdate` | Track last update for dispatch state |

(Fields: campaignId, email, subject, body, html, status, retryCount, lastErrorCategory, lastErrorMessage — used for idempotency, batching, and consumer updates.)

---

#### **`DispatchStatus.java`** (Enum – Producer)

| Value | Purpose | Why we use it |
|-------|---------|----------------|
| PENDING, IN_PROGRESS, SENT, FAILED, BOUNCED, COMPLAINT, INVALID_EMAIL, THROTTLED, TIMEOUT | Dispatch lifecycle and error classification | Type-safe status in DB and consumer logic |

---

#### **`EmailDispatchRepository.java`** (Producer)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `findByCampaignIdAndEmail(String, String)` | Find one dispatch | Consumer (optional) | Lookup for idempotency (consumer uses its own repo with lock) |
| `lockNextBatch(campaignId, status, Pageable)` | Lock next page of PENDING | `EmailService.claimPendingBatch` | Pessimistic write lock for safe batch claiming |
| `saveAll(Iterable)` | Batch save (JpaRepository) | `EmailService.seedPendingDispatches`, `claimPendingBatch` | Efficient bulk persist of dispatches |

---

#### **`ExcelUploadRecordRepository.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| (JpaRepository: save, findById, etc.) | Persist/load upload records | `ExcelUploadService` | Audit trail of every Excel upload and its outcome |

---

#### **`EmailTemplateStrategy.java`** (Strategy interface)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `getType()` | Email type this strategy handles | `EmailTemplateRegistry` constructor | Registry maps `EmailType` → strategy |
| `subject(String... params)` | Build subject line | `EmailService.seedPendingDispatches` | One subject per campaign from strategy |
| `body(String... params)` | Build body (HTML/text) | `EmailService.seedPendingDispatches` | One body per campaign; params e.g. OTP code, user name |
| `isHtml()` | Whether body is HTML | `EmailService.seedPendingDispatches` | Stored in dispatch and event so consumer sends correctly |

**Why interface:** Strategy Pattern — many implementations (Promotional, OTP, RegistrationThanks); service depends on interface, not concrete classes.

---

#### **`EmailTemplateRegistry.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| Constructor `(List<EmailTemplateStrategy>)` | Build map EmailType → strategy | Spring injection | All `@Component` strategies auto-discovered and registered |
| `getStrategy(EmailType type)` | Resolve strategy for type | `EmailService.sendEmailsByType` | Returns correct strategy or throws if missing |

**Why registry:** Single place to resolve strategy by type; no switch/if in service; new strategies only need `@Component`.

---

#### **`PromotionalEmailTemplate.java`** (Strategy impl)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `getType()` | Return PROMOTIONAL | Registry | Identifies this strategy |
| `subject(String...)` | Return configured subject | Seed dispatches | From `email.promotional.subject` |
| `body(String...)` | Load HTML template, replace placeholders | Seed dispatches | Uses `EmailTemplateLoader`, `{{REDIRECT_URL}}`, `{{IMAGE_URL}}`; fallback HTML on error |
| `fallback()` | Simple HTML when template load fails | `body` catch | Guarantees a valid body |
| `isHtml()` | true | Seed dispatches | Promotional emails are HTML |

---

#### **`OtpEmailTemplate.java`** (Strategy impl)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `getType()` | Return OTP | Registry | Identifies this strategy |
| `subject(String...)` | Return configured subject | Seed dispatches | From `email.otp.subject` |
| `body(String...)` | Build HTML with OTP | Seed dispatches | Uses `params[0]` as OTP code |
| `isHtml()` | true | Seed dispatches | OTP email is HTML |

---

#### **`RegistrationThanksEmailTemplate.java`** (Strategy impl)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `getType()` | Return REGISTRATION_THANKS | Registry | Identifies this strategy |
| `subject(String...)` | Return configured subject | Seed dispatches | From `email.registration.subject` (default if missing) |
| `body(String...)` | Build welcome HTML | Seed dispatches | Uses `params[0]` as user name in greeting |
| `isHtml()` | true | Seed dispatches | Registration thanks is HTML |

---

#### **`EmailType.java`** (Enum)

| Value | Purpose | Why we use it |
|-------|---------|----------------|
| PROMOTIONAL, OTP, REGISTRATION_THANKS | All supported email campaign types | Type-safe; used by registry and service to select strategy |

---

#### **`ErrorMessages.java`** (Constants)

| Constant | Purpose | Why we use it |
|----------|---------|----------------|
| FILE_EMPTY_OR_NULL, INVALID_FILE_FORMAT, FILE_SIZE_EXCEEDED, EXCEL_FILE_EMPTY, FAILED_TO_LOAD_TEMPLATE, FAILED_TO_PROCESS_EXCEL | File/Excel errors | Single source of truth; no magic strings |
| INVALID_EMAIL_FORMAT, DUPLICATE_EMAIL_IN_FILE, DUPLICATE_EMAIL_IN_DB, DATABASE_ERROR | Validation/DB errors | Consistent messages and types |
| PROCESSING_ERROR, NO_EMAILS_FOUND, UNEXPECTED_ERROR, VALIDATION_ERROR | General errors | Same as above |

---

#### **`EmailBatchScheduler.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `sendDailyPromotions()` | Scheduled job | Spring `@Scheduled` (e.g. fixedRate 60000) | Periodically triggers promotional campaign via `EmailService.sendPromotionalEmails()` (strategy pattern) |

---

#### **`EmailTemplateLoader.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `loadTemplate(String path)` | Load classpath file as string | `PromotionalEmailTemplate.body` | Loads HTML template for placeholder replacement; throws with `ErrorMessages.FAILED_TO_LOAD_TEMPLATE` on error |

---

#### **`WhatsappLinkUtil.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `generate(String phoneNumber, String message)` | Build wa.me link | Optional (e.g. templates or future features) | Encodes message for WhatsApp deep link |

---

#### **`GlobalExceptionHandler.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `handleInvalidFile(InvalidFileException)` | Map to 400 + ExcelUploadResponse | When invalid file thrown | Consistent API error shape for Excel upload |
| `handleExcelProcessing(ExcelProcessingException)` | Map to 500 + ExcelUploadResponse | When Excel processing fails | Same response DTO for client |
| `handleAny(Exception, HttpServletRequest)` | Catch-all → 500 + ApiErrorResponse | Any other exception | Prevents raw stack traces; includes path and timestamp |

---

#### **`InvalidFileException.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| Constructor `(message, fileName)` | Carry message and file name | `ExcelUploadService.validateFileOrThrow` | Handler can return filename in response |
| `getFileName()` | Return file name | GlobalExceptionHandler, response | API and logging |

---

#### **`ExcelProcessingException.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| Constructor `(message, fileName, cause)` | Wrap processing failure | `ExcelUploadService.processExcelFile` catch | Handler returns message and fileName; cause for logging |
| `getFileName()` | Return file name | GlobalExceptionHandler | API response |

---

#### **`ApiErrorResponse.java`** (DTO)

Fields: timestamp, status, error, message, path — used by `handleAny` for generic 500 responses. **Why:** Consistent JSON shape for non-Excel API errors.

---

#### **`ExcelUploadResponse.java`** / **`ExcelUploadError.java`** (DTOs)

**ExcelUploadResponse:** success, message, totalRowsProcessed, successfulEmails, failedEmails, duplicateEmails, uploadRecordId, errors, fileName — returned by upload API and exception handlers. **Why:** Single response contract for success and failure.

**ExcelUploadError:** rowNumber, email, errorMessage, errorType — per-row error in `errors` list. **Why:** Client can show which rows failed and why.

---

### **Module: email-consumer-service**

#### **`EmailConsumerServiceApplication.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `main(String[] args)` | Entry point | JVM startup | Boots consumer service (Kafka + SES) |

---

#### **`EmailConsumerService.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `consume(EmailEvent event)` | Kafka listener | Spring Kafka (topic `email-events`) | Entry for each message: lock/load or create dispatch → if not SENT, send with retry |
| `lockAndMarkInProgress(EmailEvent)` | Lock row, create if missing, mark IN_PROGRESS | `consume` | Idempotency: one row per (campaignId, email); pessimistic lock; create with isHtml/retryCount from event |
| `createDispatch(EmailEvent)` | Create new EmailDispatch from event | `lockAndMarkInProgress` | When consumer sees event before producer row exists (e.g. timing); sets isHtml and retryCount 0 |
| `sendWithRetry(EmailDispatch, EmailEvent)` | Send with retries and backoff | `consume` | Calls throttle → sendWithSes; on exception classifies and either retries (THROTTLED/TIMEOUT/SERVER_ERROR) or marks terminal and persists failure |
| `sendWithSes(EmailEvent)` | Call AWS SES SendEmail | `sendWithRetry` | Builds subject/body (HTML or text from event.isHtml()), sends; throws on SES/throttle/timeout |
| `throttle()` | Respect per-second send cap | Before each `sendWithSes` | Reduces ThrottlingException from SES |
| `classify(Exception)` | Map exception to ErrorCategory | `sendWithRetry` | THROTTLED, TIMEOUT, SERVER_ERROR (retryable) vs INVALID_EMAIL, BOUNCE, SPAM, OTHER (terminal) |
| `shouldRetry(ErrorCategory)` | Decide if retry allowed | `sendWithRetry` | Only THROTTLED, TIMEOUT, SERVER_ERROR retried |
| `mapToStatus(ErrorCategory)` | Map category to DispatchStatus | `sendWithRetry` | Terminal status for DB (TIMEOUT, BOUNCED, COMPLAINT, INVALID_EMAIL, FAILED) |
| `persistFailure(EmailEvent, attempts, category, ex)` | Save to failed_emails | `sendWithRetry` on terminal | Audit and possible manual retry; reason truncated to 2000 chars |
| `updateDispatch(dispatch, status, category, message, attempts)` | Update dispatch row | `sendWithRetry` | Persist final status, retryCount, lastErrorCategory, lastErrorMessage in transaction |
| `sleepQuietly(long delayMs)` | Backoff sleep | `sendWithRetry` | Exponential-ish backoff between retries; restores interrupt flag |

**Why this flow:** Idempotency (lock + SENT check), safe retries (only for throttle/timeout/5xx), terminal statuses and failure table for analytics and reputation, throttle to stay under SES limits.

---

#### **`KafkaConsumerConfig.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `consumerFactory()` | Consumer factory bean | Spring, listener factory | Bootstrap, group id, auto-offset, String key + JSON value deserializer for `EmailEvent` |
| `kafkaListenerContainerFactory()` | Listener container factory | `@KafkaListener` | Concurrency 3 for throughput |

---

#### **`SesConfig.java`**

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `sesClient()` | SES client bean | `EmailConsumerService` | Region from `aws.ses.region`; used to call SendEmail |

---

#### **`EmailDispatch.java`** / **`DispatchStatus.java`** / **`FailedEmail.java`** (Consumer entities)

Same logical role as producer entities; consumer uses them with lock and update. **FailedEmail:** id, email, reason, retryCount — persisted by `persistFailure` for audit.

---

#### **`EmailDispatchRepository.java`** (Consumer)

| Method | Purpose | Usage | Why we use it |
|--------|---------|--------|----------------|
| `lockByCampaignAndEmail(campaignId, email)` | Pessimistic lock one row | `EmailConsumerService.lockAndMarkInProgress` | Idempotency and safe create-or-update |
| `countByCampaignId` / `countByCampaignIdAndStatus` | Count by campaign (and status) | Optional (e.g. reputation guard) | Can support bounce/complaint rate checks |

---

#### **`FailedEmailRepository.java`**

JpaRepository for FailedEmail — used by `EmailConsumerService.persistFailure` to save failed attempts.

---

## 🔄 **HOW THE SYSTEM WORKS (FLOW DIAGRAM)**

```
1. User/Admin triggers email campaign
   │
   ▼
2. EmailController receives POST /emails/send-promotions
   │
   ▼
3. EmailService.sendPromotionalEmails() is called
   │
   ▼
4. UserRepository fetches active users from MySQL database
   │
   ▼
5. Users are processed in batches (500 at a time)
   │
   ▼
6. For each user, EmailProducerService creates EmailEvent
   │
   ▼
7. EmailEvent is published to Kafka topic "email-events"
   │
   ▼
8. Kafka stores the message in topic
   │
   ▼
9. EmailConsumerService (running on different service) consumes message
   │
   ▼
10. EmailConsumerService attempts to send email with SES
    │
    ├─► Success: Email sent, dispatch marked SENT (idempotent guard)
    │
    ├─► Retry path: only for throttling/timeouts/5xx (backoff)
    │
    └─► Terminal failure: dispatch marked (BOUNCED/INVALID_EMAIL/COMPLAINT/FAILED/THROTTLED/TIMEOUT) and saved to `failed_emails`

Reputation Guard: If bounce >5% or complaints >0.1% for the campaign, further sends are halted.
```

---

## ❓ **PROVIDER CHOICE & HARDENING SUMMARY**

- **Provider:** AWS SES only (SMTP removed). SES region and source address are configurable via properties.
- **Rate Limiting:** Enforced per-second cap (`aws.ses.max-send-rate-per-second`) to stay below SES send rate and avoid `ThrottlingException`.
- **Idempotency:** `campaignId + email` unique in `email_dispatches`; consumer skips already `SENT` rows to prevent duplicates on Kafka re-delivery.
- **Scheduler Safety:** Producer seeds `email_dispatches`, locks batches with `PESSIMISTIC_WRITE`, and marks rows `IN_PROGRESS` before publishing to Kafka—prevents double publish.
- **Error Classification:** Retries only on throttling/timeouts/5xx; terminal statuses for invalid email, bounce, spam/complaint with reasons persisted.
- **Reputation Protection:** Campaign send halts if bounce rate >5% or complaint rate >0.1% (configurable thresholds); hook SES SNS for bounces/complaints for best accuracy.
- **Defaults:** Batch size 500; default subject/body are configurable properties (no emojis to avoid encoding surprises).

---

## 📊 **DATABASE SCHEMA**

### **`users` Table (Producer Service)**

```sql
CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    email VARCHAR(255),
    active BOOLEAN
);
```

### **`excel_upload_records` Table (Producer Service)**

```sql
CREATE TABLE excel_upload_records (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    file_name VARCHAR(255) NOT NULL,
    file_size BIGINT,
    total_rows_processed INT,
    successful_emails INT,
    failed_emails INT,
    duplicate_emails INT,
    status VARCHAR(50) NOT NULL,
    error_summary TEXT,
    uploaded_by VARCHAR(255),
    created_at TIMESTAMP NOT NULL
);
```

### **`failed_emails` Table (Consumer Service)**

```sql
CREATE TABLE failed_emails (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    email VARCHAR(255),
    reason VARCHAR(2000),
    retry_count INT
);
```

### **`email_dispatches` Table (Producer & Consumer)**

```sql
CREATE TABLE email_dispatches (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    campaign_id VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    body TEXT,
    status VARCHAR(50) NOT NULL,
    retry_count INT,
    last_error_category VARCHAR(255),
    last_error_message VARCHAR(2000),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_campaign_email UNIQUE (campaign_id, email)
);
```

---

## 🚀 **HOW TO RUN THE APPLICATION**

### **Prerequisites:**

1. Java 17 installed
2. MySQL database running
3. Apache Kafka running on localhost:9092
4. Maven installed

### **Steps:**

1. **Start MySQL:**

   ```bash
   # Create database
   CREATE DATABASE emails;
   ```

2. **Start Kafka:**

   ```bash
   # Start Zookeeper
   zookeeper-server-start.sh config/zookeeper.properties

   # Start Kafka
   kafka-server-start.sh config/server.properties

   # Create topic
   kafka-topics.sh --create --topic email-events --bootstrap-server localhost:9092
   ```

3. **Build Project:**

   ```bash
   mvn clean install
   ```

4. **Start Producer Service:**

   ```bash
   cd email-producer-service
   mvn spring-boot:run
   ```

5. **Start Consumer Service:**

   ```bash
   cd email-consumer-service
   mvn spring-boot:run
   ```

6. **Trigger Email Campaign:**
   ```bash
   curl -X POST http://localhost:8888/emails/send-promotions
   ```

7. **Upload Excel File with Emails:**
   ```bash
   curl -X POST -F "file=@emails.xlsx" http://localhost:8888/excel/upload
   ```
   
   **Response Example:**
   ```json
   {
     "success": true,
     "message": "Processed successfully: 950, Failed: 30, Duplicates skipped: 20",
     "totalRowsProcessed": 1000,
     "successfulEmails": 950,
     "failedEmails": 30,
     "duplicateEmails": 20,
     "uploadRecordId": 1,
     "errors": [
       {
         "rowNumber": 50,
         "email": "invalid-email",
         "errorMessage": "Invalid email format",
         "errorType": "VALIDATION_ERROR"
       }
     ],
     "fileName": "emails.xlsx"
   }
   ```

---

## 📝 **SUMMARY**

### **What This Application Does:**

1. ✅ Retrieves users from MySQL database
2. ✅ Publishes email events to Kafka (asynchronous, batched)
3. ✅ Consumes events and sends emails via AWS SES with rate limiting
4. ✅ Implements safe retries (throttle/timeout/5xx only) with backoff
5. ✅ Tracks failed emails and dispatch state in database
6. ✅ Processes emails in batches (500 at a time) with scheduler
7. ✅ Supports manual trigger and scheduled runs
8. ✅ Enforces idempotency per campaign (`campaignId + email`)
9. ✅ Applies reputation guard (bounce/complaint thresholds)
10. ✅ **Uploads Excel files containing emails and stores them in database**
11. ✅ **Handles Excel processing errors gracefully - continues even if errors occur**
12. ✅ **Validates email format and detects duplicates**
13. ✅ **Provides detailed error reporting per row**
14. ✅ **Tracks all Excel uploads with statistics**

### **Key Hardening Additions**

- SES-only provider with region/source configurable
- Per-second send throttling to stay under SES limits
- Error classification and terminal status mapping (no retry on invalid/bounce/spam)
- Unique `(campaignId, email)` plus dispatch locking to avoid duplicates
- Bounce/complaint thresholds to pause risky campaigns

### **Is the Architecture Correct?**

**✅ YES!** The architecture remains scalable (Kafka + microservices), reliable (idempotency, retries, failure tracking), and safe for SES (rate limiting + reputation guard).

---

## 🔧 **TROUBLESHOOTING: "Unable to load credentials"**

If you see **`email_dispatches`** with `status = FAILED`, **`last_error_message`** like *"Unable to load credentials from any of the providers..."*, and **`failed_emails`** with the same reason, the **application logic is working correctly**. The failure is due to **AWS credentials not being available** to the consumer when it calls SES.

**What is working:**
- Producer sends events to Kafka
- Consumer consumes events and attempts to send via SES
- On failure, consumer updates `email_dispatches` (status, last_error_category, last_error_message, retry_count)
- Consumer saves failed attempts to `failed_emails` (email, reason, retry_count)
- Retry logic: credential errors are classified as **OTHER** and are **not retried** (correct, because retrying without credentials would fail again). So **retry_count = 1** means one attempt was made and no retries were performed for this terminal error.

**How to fix "Unable to load credentials":**

1. **Option A – Environment variables (recommended for local/dev)**  
   Set before starting the consumer:
   - `AWS_ACCESS_KEY_ID` – Your AWS access key
   - `AWS_SECRET_ACCESS_KEY` – Your AWS secret key  
   Optionally: `AWS_REGION` (e.g. `ap-south-1`) if not set in `application.properties`.

2. **Option B – AWS CLI profile**  
   Run `aws configure` and set default profile, or set `AWS_PROFILE=your-profile` when starting the consumer.

3. **Option C – IAM role (recommended for EC2/ECS/Lambda)**  
   Attach an IAM role to the instance/task with permission to call `ses:SendEmail`. No access keys in code or config.

4. **SES source address**  
   In `application.properties`, set `aws.ses.source-email` to an **SES-verified** email or domain (e.g. `noreply@yourdomain.com`). Sending from an unverified address will also fail.

After credentials and source address are correct, restart the consumer. New campaigns should send successfully; existing **FAILED** rows in `email_dispatches` and `failed_emails` remain as an audit trail.

---

## 🔐 **SECURITY RECOMMENDATIONS**

1. **Never commit credentials to Git:**
   - Use environment variables/secret stores for AWS credentials and SES source address
   - Use Spring profiles for different environments

2. **Principle of Least Privilege (AWS):**
   - Use IAM users/roles scoped to SES send and relevant SNS topics only

3. **Encrypt Sensitive Data:**
   - Use secrets management tools (AWS Secrets Manager / Parameter Store)
   - Avoid logging SES credentials or raw bounce/complaint payloads

4. **Reputation Monitoring:**
   - Subscribe SES bounce/complaint notifications to SNS and feed metrics into monitoring

---

## 📚 **TECHNOLOGY STACK**

- **Language:** Java 17
- **Framework:** Spring Boot 3.2.5
- **Message Queue:** Apache Kafka
- **Database:** MySQL
- **Build Tool:** Maven
- **Email Service:** AWS SES
- **ORM:** Spring Data JPA / Hibernate

---

## 🎓 **FOR BEGINNERS: KEY CONCEPTS**

### **Microservices:**

- Breaking application into smaller, independent services
- Each service has its own responsibility
- Services communicate via messaging (Kafka)

### **Event-Driven Architecture:**

- Services communicate through events (messages)
- Producer publishes events, Consumer consumes events
- Loose coupling between services

### **Kafka:**

- Message queue/broker
- Stores messages until consumed
- Ensures no message loss
- Supports multiple consumers

### **AWS SES:**

- Managed email sending service
- Enforces sending limits and reputation safeguards
- Supports API-based sending (used here) with verified domains and identities

### **Retry Mechanism:**

- If something fails, try again
- Prevents temporary failures from causing permanent errors
- Improves reliability

---

---

## 📤 **EXCEL UPLOAD FEATURE**

### **Overview**

The Excel Upload feature lets an admin/user upload an Excel sheet containing many email addresses and safely import them into the `users` table.

This feature is written using a clean layered structure:

- **Controller layer**: Only accepts HTTP request data and returns HTTP responses
- **Service layer**: Contains ALL business logic (parsing Excel, validation, duplicate detection, batch saves, error aggregation)
- **Repository layer**: Only talks to the database (Spring Data JPA)
- **DTOs**: Only used to shape the API response
- **Global exception handler**: Converts “unexpected/invalid file” errors into clean HTTP responses (no try/catch in controller)

### **Key Features**

1. **File Format Support:**
   - Supports both .xlsx (Excel 2007+) and .xls (Excel 97-2003) formats
   - Maximum file size: 10MB
   - Automatic email column detection (searches for "email" or "e-mail" header)

2. **Robust Error Handling:**
   - **File-level errors:** Invalid format, empty file, size exceeded → Returns error immediately
   - **Row-level errors:** Invalid email format, duplicate emails → Logs error, continues processing
   - **Batch-level errors:** Database save failures → Logs errors for affected batch, continues with next batch
   - **Graceful degradation:** If error occurs at row 50, processing continues for remaining rows

3. **Email Validation:**
   - Validates email format using regex pattern
   - Checks for duplicates within the Excel file
   - Checks for duplicates in database
   - Skips invalid/duplicate emails and continues processing

4. **Batch Processing:**
   - Processes emails in configurable batches (default: 100)
   - Prevents memory issues with large files
   - Isolates errors to specific batches

5. **Detailed Reporting:**
   - Returns total rows processed
   - Returns count of successful, failed, and duplicate emails
   - Provides detailed error list with row numbers and error types
   - Creates upload record in database for audit trail

---

### **File-by-file explanation (Beginner-friendly)**

#### **1) `ExcelUploadController` (Controller layer)**

**What it is:** A Spring REST controller that exposes endpoints like `POST /excel/upload`.

**What it should do (and what we do):**
- Read input from the request (the uploaded Excel file)
- Call the service
- Return the service response

**What it should NOT do:**
- No Excel parsing
- No validation logic
- No heavy try/catch blocks

This keeps controllers simple and easy to maintain.

#### **2) `ExcelUploadService` (Service layer)**

**What it is:** The “brain” of the feature.

**What it does:**
- Validates file (empty, wrong extension, >10MB)
- Reads the Excel workbook (Apache POI)
- Detects email column based on header (email/e-mail) or uses configured index
- Extracts emails with correct **row numbers** (so errors point to the right row)
- Validates each email format
- Detects duplicates:
  - duplicates inside the same Excel file
  - duplicates already existing in the database
- Saves users in batches for performance
- If a **batch save fails**, it retries per-row saves to isolate exactly which email caused the DB error
  - This is how we handle “error at 50th email” without stopping row 51..200
- Produces a final `ExcelUploadResponse` summarizing success/failed/duplicates + error list

**Why it helps:** service-layer code is reusable (controller, scheduler, other APIs can call it later) and is the right place for business rules.

#### **3) `UserRepository` (Repository layer)**

**What it is:** Spring Data JPA interface to access `users` table.

**Why we need it:** it removes manual SQL and gives us safe query methods.

**Excel feature additions:**
- `existsByEmailIgnoreCase(email)` to check duplicates quickly
- `findByEmailInLower(...)` to batch-check existing emails efficiently (lowercased match)

#### **4) `ExcelUploadRecord` (Entity layer)**

**What it is:** A JPA entity mapped to a database table.

**Why we need it:** it gives us an audit log of each upload:
- file name/size
- totals (processed/success/failed/duplicates)
- status (COMPLETED / PARTIAL_SUCCESS / FAILED)
- error summary

This is very useful in production: you can track what was uploaded and what happened.

#### **5) `ExcelUploadRecordRepository` (Repository layer)**

**What it is:** JPA repository for `ExcelUploadRecord`.

**Why it helps:** saving and reading upload audit history becomes simple (`save`, `findById`, etc.).

#### **6) `ExcelUploadResponse` + `ExcelUploadError` (DTO layer)**

**What they are:** DTOs are “response shapes” for the API.

**Why we need them:**
- The client (Postman/frontend) needs a clean response
- We don’t want to expose JPA entities directly in API responses
- We can return per-row errors like:
  - `rowNumber`
  - `email`
  - `errorType`
  - `errorMessage`

#### **7) `GlobalExceptionHandler` (Cross-cutting layer)**

**What it is:** A single place to catch exceptions and convert them into HTTP responses.

**Why we need it:**
- Keeps controller free from try/catch noise
- Ensures consistent error responses

In Excel upload:
- invalid file errors become **400 Bad Request**
- unexpected processing errors become **500 Internal Server Error**

### **API Endpoint**

**POST `/excel/upload`**

**Request:**
- Content-Type: `multipart/form-data`
- Parameter: `file` (Excel file)

**Response:**
```json
{
  "success": true,
  "message": "Processed successfully: 950, Failed: 30, Duplicates skipped: 20",
  "totalRowsProcessed": 1000,
  "successfulEmails": 950,
  "failedEmails": 30,
  "duplicateEmails": 20,
  "uploadRecordId": 1,
  "errors": [
    {
      "rowNumber": 50,
      "email": "invalid-email",
      "errorMessage": "Invalid email format",
      "errorType": "VALIDATION_ERROR"
    },
    {
      "rowNumber": 75,
      "email": "duplicate@example.com",
      "errorMessage": "Email already exists in database",
      "errorType": "DUPLICATE"
    }
  ],
  "fileName": "emails.xlsx"
}
```

### **Error Types**

- **VALIDATION_ERROR:** Invalid email format
- **DUPLICATE:** Email already exists (in file or database)
- **DATABASE_ERROR:** Database save failure
- **INVALID_FORMAT:** Cell value cannot be converted to email
- **PROCESSING_ERROR:** Unexpected error during processing

### **Configuration**

Properties in `application.properties`:

```properties
excel.upload.batch-size=100              # Emails processed per batch
excel.upload.email-column-index=0        # Default column index (if header not found)
excel.upload.default-active=true         # Default active status for imported users
```

### **Testing helper (Optional)**

We also include a test utility that generates a ready-to-upload Excel file:

- `email-producer-service/src/test/java/com/ltp/emailproducerservice/GenerateSampleEmailsExcelTest.java`
- Output: `email-producer-service/target/sample-emails-200.xlsx`

It generates 200 rows:
- 180 valid unique emails
- 10 duplicates
- 10 invalid formats (to test validation errors)

### **Database Schema**

The `excel_upload_records` table tracks all uploads:

- Stores file metadata (name, size)
- Tracks processing statistics (successful, failed, duplicates)
- Records status (COMPLETED, PARTIAL_SUCCESS, FAILED)
- Stores error summary
- Timestamps for audit trail

### **Example Usage**

```bash
# Upload Excel file
curl -X POST -F "file=@emails.xlsx" http://localhost:8888/excel/upload

# Health check
curl http://localhost:8888/excel/health
```

### **Error Handling Example**

If an Excel file has 1000 rows and:
- Row 50 has invalid email format → Error logged, processing continues
- Row 75 has duplicate email → Error logged, processing continues
- Rows 200-250 have database connection issue → Batch error logged, processing continues
- Remaining rows processed successfully

**Result:** 950 emails saved, 30 failed, 20 duplicates skipped. System continues processing despite errors.

---

## 🏭 **STRATEGY DESIGN PATTERN IMPLEMENTATION**

### **Overview**

The application uses the **Strategy Design Pattern** to handle different types of emails (Promotional, OTP, Registration Thanks) in a clean, extensible way.

### **Why Strategy Pattern?**

1. **Open/Closed Principle**: Open for extension (new strategies), closed for modification
2. **Single Responsibility**: Each strategy class handles one email type
3. **Dependency Inversion**: Service depends on abstraction (`EmailTemplateStrategy` interface) and registry, not concrete implementations
4. **Easy Testing**: Can mock strategies or registry for unit tests
5. **Auto-discovery**: New strategies are auto-registered by Spring when annotated with `@Component`

### **How It Works**

```
EmailController
    │
    ▼
EmailService.sendEmailsByType(EmailType, params...)
    │
    ▼
EmailTemplateRegistry.getStrategy(EmailType)
    │
    ▼
EmailTemplateStrategy (interface)
    │
    ├─► PromotionalEmailTemplate  → Loads HTML template, replaces placeholders
    ├─► OtpEmailTemplate         → Generates OTP email HTML
    └─► RegistrationThanksEmailTemplate → Generates welcome email HTML
```

### **Adding a New Email Type (Example: PASSWORD_RESET)**

**Step 1:** Add to enum
```java
// EmailType.java
public enum EmailType {
    PROMOTIONAL,
    OTP,
    REGISTRATION_THANKS,
    PASSWORD_RESET  // NEW
}
```

**Step 2:** Create a new strategy class
```java
@Component
public class PasswordResetEmailTemplate implements EmailTemplateStrategy {
    @Override
    public EmailType getType() { return EmailType.PASSWORD_RESET; }
    @Override
    public String subject(String... params) { return "Reset your password"; }
    @Override
    public String body(String... params) { return "<p>Reset link: " + params[0] + "</p>"; }
    @Override
    public boolean isHtml() { return true; }
}
```

**Step 3:** Add controller endpoint (optional)
```java
@PostMapping("/send-password-reset")
public ResponseEntity<String> sendPasswordReset(@RequestParam String resetLink) {
    emailService.sendEmailsByType(EmailType.PASSWORD_RESET, resetLink);
    return ResponseEntity.ok("Password reset emails sending started");
}
```

**That's it!** No changes needed to `EmailService`, `EmailTemplateRegistry`, or core logic. The new strategy is auto-discovered by Spring.

### **Promotional Email with Clickable Image**

**Feature:** Promotional emails contain a **full-width clickable image**. Clicking anywhere on the image redirects to a configurable website URL.

**Implementation:**

1. **Template:** `templates/disa_whatsapp_email.html`
   - Wraps entire image in `<a>` tag
   - Uses `{{REDIRECT_URL}}` placeholder
   - Uses `{{IMAGE_URL}}` placeholder

2. **Configuration:**
   ```properties
   email.promotional.image-url=https://your-cdn.com/promotional-image.png
   email.promotional.redirect-url=https://your-website.com/landing-page
   ```

3. **Strategy (`PromotionalEmailTemplate`):**
   - Loads template and replaces `{{REDIRECT_URL}}` and `{{IMAGE_URL}}`
   - Fallback HTML if template load fails

**Benefits:**
- No hardcoded URLs (configurable per environment)
- Easy to change image or redirect URL without code changes
- Professional HTML email with full-width clickable area

---

## 📅 **DATE FORMATTING**

### **Standard Format**

All date fields in entities and DTOs use consistent JSON formatting:

```java
@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy hh:mm:ss")
private Instant createdAt;
```

**Format:** `dd-MM-yyyy hh:mm:ss` (e.g., `28-01-2026 11:30:45`)

### **Entities with Date Formatting**

- `EmailDispatch.createdAt` and `updatedAt`
- `ExcelUploadRecord.createdAt`
- `ApiErrorResponse.timestamp`

**Why Consistent Formatting?**

- **API Consistency**: All dates returned in same format
- **Frontend Friendly**: Easy to parse and display
- **Readable**: Human-readable format (not ISO-8601)
- **Timezone**: Uses server timezone (can be configured if needed)

---

## 🚨 **ERROR MESSAGE MANAGEMENT**

### **Centralized Error Messages**

All error messages are defined in `ErrorMessages` constants class:

```java
public static final String FILE_EMPTY_OR_NULL = "File is empty or missing";
public static final String INVALID_EMAIL_FORMAT = "Invalid email format";
// ... etc
```

### **Benefits**

1. **No Magic Strings**: Prevents typos and hardcoded messages
2. **Consistency**: Same error message everywhere
3. **Maintainability**: Change in one place, updates everywhere
4. **Internationalization Ready**: Easy to replace with i18n keys later

### **Usage**

```java
// ❌ BAD: Hardcoded string
throw new InvalidFileException("File is empty", fileName);

// ✅ GOOD: Using constant
throw new InvalidFileException(ErrorMessages.FILE_EMPTY_OR_NULL, fileName);
```

---

**Document Created:** Comprehensive documentation for email marketing application
**Last Updated:** February 3, 2026
**Status:** Architecture documented, SES-hardened implementation in place, Excel upload feature added, **Strategy Pattern** implemented (upgraded from factory), Date formatting standardized, Error messages centralized. Consumer DB insertion fixed (isHtml, retryCount set on createDispatch). **Methods Reference** added: all files and all methods documented with usage, need, and rationale.
