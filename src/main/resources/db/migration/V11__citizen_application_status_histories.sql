CREATE TABLE citizen_application_status_histories (

                                                      history_id UUID PRIMARY KEY,

                                                      application_id UUID NOT NULL,

                                                      status VARCHAR(50) NOT NULL,

                                                      status_date_time TIMESTAMP NOT NULL,

                                                      changed_by VARCHAR(100),

                                                      remarks TEXT,

                                                      CONSTRAINT fk_status_history_application
                                                          FOREIGN KEY (application_id)
                                                              REFERENCES citizen_applications(internal_id)
                                                              ON DELETE CASCADE
);