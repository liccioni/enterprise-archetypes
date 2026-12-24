import { describe, expect, it } from "vitest";
import { addressesFrom } from "./addresses";

describe("addressesFrom", () => {
  it("gives no postal address when line, city and post code are all blank", () => {
    expect(addressesFrom({ line: " ", city: "", postCode: "", country: "GB", phoneCountry: "44" })).toEqual([]);
  });

  it("gives a postal address when any of line, city or post code is filled, with the country upper-cased", () => {
    expect(addressesFrom({ city: " London ", country: "gb", uses: ["home"] })).toEqual([
      { kind: "GEOGRAPHIC", lines: [], city: "London", zipOrPostCode: undefined, country: "GB", uses: ["home"] },
    ]);
    expect(addressesFrom({ line: "1 High St", postCode: "N1 1AA" })[0]).toMatchObject({
      lines: ["1 High St"],
      zipOrPostCode: "N1 1AA",
    });
  });

  it("gives a phone address when the number is filled", () => {
    expect(addressesFrom({ phoneCountry: "44", phoneArea: "20", phoneNumber: "7946 0000" })).toEqual([
      {
        kind: "TELECOM",
        countryCode: "44",
        nationalDirectDialingPrefix: "0",
        areaCode: "20",
        number: "7946 0000",
        uses: undefined,
      },
    ]);
  });

  it("gives an email address when given", () => {
    expect(addressesFrom({ email: " a@b.c " })).toEqual([{ kind: "EMAIL", emailAddress: "a@b.c", uses: undefined }]);
  });
});
