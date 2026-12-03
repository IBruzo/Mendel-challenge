package com.mendel.challenge.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class TransactionControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void putTransactionWithoutParentReturnsOk() throws Exception {
        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void putTransactionWithParentAndOutOfOrderParentReturnsOk() throws Exception {
        mockMvc.perform(put("/transactions/11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 10000,
                                  "type": "shopping",
                                  "parent_id": 10
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void putTransactionAllowsUpsertNegativeAndZeroAmounts() throws Exception {
        mockMvc.perform(put("/transactions/30")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -250.75,
                                  "type": "refund"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(put("/transactions/30")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 0,
                                  "type": "adjustment"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void putTransactionRejectsSelfReferenceWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/40")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars",
                                  "parent_id": 40
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Cyclic Transaction Reference"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void putTransactionRejectsCycleWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/50")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/51")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 200,
                                  "type": "shopping",
                                  "parent_id": 50
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/50")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars",
                                  "parent_id": 51
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Cyclic Transaction Reference"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void putTransactionRejectsInvalidPayloadWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/60")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "   "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.type").exists());
    }

    @Test
    void putTransactionRejectsMalformedJsonWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/61")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Malformed Request Body"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void putTransactionRejectsUnknownJsonFieldWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/62")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars",
                                  "parentId": 10
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Unknown Request Field"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void putTransactionRejectsOutOfRangeAmountWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/63")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 1e9999999,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void putTransactionRejectsInvalidPathParameterWithProblemDetail() throws Exception {
        mockMvc.perform(put("/transactions/abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Invalid Path Parameter"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getTransactionsByTypeReturnsMatchingIdsAndEmptyListWhenAbsent() throws Exception {
        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 10000,
                                  "type": "shopping",
                                  "parent_id": 10
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/12")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "shopping",
                                  "parent_id": 11
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/types/cars"))
                .andExpect(status().isOk())
                .andExpect(content().json("[10]"));

        mockMvc.perform(get("/transactions/types/shopping"))
                .andExpect(status().isOk())
                .andExpect(content().json("[11, 12]"));

        mockMvc.perform(get("/transactions/types/nonexistent"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void getTransactionsByTypeReflectsUpsertTypeChange() throws Exception {
        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "travel"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/types/cars"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        mockMvc.perform(get("/transactions/types/travel"))
                .andExpect(status().isOk())
                .andExpect(content().json("[10]"));
    }

    @Test
    void getTransactionSumReturnsTransitiveSumMatchingSpecExamples() throws Exception {
        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 10000,
                                  "type": "shopping",
                                  "parent_id": 10
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/12")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "shopping",
                                  "parent_id": 11
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(20000));

        mockMvc.perform(get("/transactions/sum/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(15000));

        mockMvc.perform(get("/transactions/sum/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(5000));
    }

    @Test
    void getTransactionSumHandlesOutOfOrderParentArrival() throws Exception {
        mockMvc.perform(put("/transactions/11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 10000,
                                  "type": "shopping",
                                  "parent_id": 10
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/10"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Transaction Not Found"))
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(put("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(15000));
    }

    @Test
    void getTransactionSumReflectsUpsertReparentingAndExactDecimalPrecision() throws Exception {
        mockMvc.perform(put("/transactions/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 0.1,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 0.2,
                                  "type": "cars",
                                  "parent_id": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(0.3));

        mockMvc.perform(put("/transactions/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -0.05,
                                  "type": "refund",
                                  "parent_id": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(0.05));

        mockMvc.perform(put("/transactions/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -0.05,
                                  "type": "refund"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(0.1));
    }

    @Test
    void getTransactionSumReturnsNotFoundProblemDetailWhenMissing() throws Exception {
        mockMvc.perform(get("/transactions/sum/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Transaction Not Found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getTransactionSumRejectsInvalidPathParameterWithProblemDetail() throws Exception {
        mockMvc.perform(get("/transactions/sum/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Invalid Path Parameter"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void putTransactionWithExplicitNullParentDetachesChild() throws Exception {
        mockMvc.perform(put("/transactions/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 50,
                                  "type": "cars",
                                  "parent_id": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 50,
                                  "type": "cars",
                                  "parent_id": null
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(100));
    }

    @Test
    void getTransactionSumCalculatesBranchingTreeCorrectly() throws Exception {
        mockMvc.perform(put("/transactions/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "root"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 200,
                                  "type": "branch",
                                  "parent_id": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 300,
                                  "type": "branch",
                                  "parent_id": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/transactions/4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 50,
                                  "type": "leaf",
                                  "parent_id": 2
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/transactions/sum/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(650));

        mockMvc.perform(get("/transactions/sum/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(250));

        mockMvc.perform(get("/transactions/sum/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum").value(300));
    }

    @Test
    void unsupportedHttpMethodReturnsProblemDetail() throws Exception {
        mockMvc.perform(post("/transactions/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100,
                                  "type": "cars"
                                }
                                """))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void openApiDocsEndpointReturnsTransactionPaths() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/transactions/{transaction_id}'].put").exists())
                .andExpect(jsonPath("$.paths['/transactions/types/{type}'].get").exists())
                .andExpect(jsonPath("$.paths['/transactions/sum/{transaction_id}'].get").exists())
                .andExpect(jsonPath("$.paths['/health'].get.tags[0]").value("Health"));
    }
}
