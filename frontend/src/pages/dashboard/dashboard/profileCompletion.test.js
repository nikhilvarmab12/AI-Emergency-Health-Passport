import assert from "node:assert/strict";
import test from "node:test";
import { getBloodGroupChecklistStatus } from "./profileCompletionStatus.js";

test("blank blood groups are not provided and explicit unknown values need attention", () => {
    for (const value of [null, undefined, "", "   "]) {
        assert.equal(getBloodGroupChecklistStatus(value), "Not provided");
    }

    for (const value of ["Unknown", " unknown ", "UNKNOWN"]) {
        assert.equal(getBloodGroupChecklistStatus(value), "Needs attention");
    }
});

test("recorded blood groups remain complete checklist items", () => {
    for (const value of ["A+", "O-", "AB+", "B-"]) {
        assert.equal(getBloodGroupChecklistStatus(value), "Provided");
    }
});
