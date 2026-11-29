package com.insurance.rag;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a realistic 40-page Health Insurance Policy PDF (POL-HEALTH-2026.pdf)
 * so we can test PagePdfDocumentReader + TokenTextSplitter on a real multi-page PDF.
 */
class GenerateHealthPolicyPdfTest {

    private static final String[][] CHAPTERS = {
            {"1", "Policy Overview & Eligibility",
                    "Policy POL-HEALTH-2026 (ShieldSure Comprehensive Family Floater Health Insurance) provides medical and hospitalization coverage up to INR 1,500,000 per policy year for the primary insured, spouse, and up to two dependent children aged 91 days to 25 years. Entry age for adults is 18 to 65 years with lifelong renewability subject to timely premium payment."},
            {"2", "In-Patient Hospitalization Coverage",
                    "Covers reasonable and customary medical expenses for medically necessary in-patient hospitalization exceeding 24 consecutive hours due to illness or accidental injury. Covered items include room rent up to Single Private AC Room category, nursing charges, surgeon fees, anesthetist fees, operation theater charges, blood, oxygen, and diagnostic imaging."},
            {"3", "ICU & Critical Care Benefits",
                    "Intensive Care Unit (ICU) and Intensive Cardiac Care Unit (ICCU) charges are covered at actuals without any daily sub-limit up to the full Sum Insured of INR 1,500,000. Ventilator support, continuous cardiac monitoring, and specialist intensivist consultations during ICU admission are fully included."},
            {"4", "Pre-Hospitalization & Post-Hospitalization Expenses",
                    "Medical expenses incurred up to 60 days immediately prior to the date of hospitalization (diagnostic tests, doctor consultations, prescribed medicines) and up to 90 days immediately after discharge for follow-up care directly related to the hospitalized condition are reimbursable under POL-HEALTH-2026."},
            {"5", "Daycare Procedures (Under 24 Hours)",
                    "Covers 540 listed modern daycare surgeries and treatments requiring less than 24 hours of hospitalization due to technological advancement, including cataract surgery, chemotherapy, radiotherapy, hemodialysis, arthroscopy, lithotripsy, and coronary angiography."},
            {"6", "Road & Air Ambulance Coverage",
                    "Emergency road ambulance charges to transport the insured to the nearest network hospital are covered up to INR 5,000 per hospitalization. Emergency domestic air ambulance evacuation for life-threatening trauma or cardiac emergencies is covered up to INR 250,000 per policy year with prior medical approval."},
            {"7", "Maternity & Newborn Baby Coverage",
                    "Maternity expenses for normal delivery (up to INR 50,000) or cesarean section delivery (up to INR 75,000) are covered after a mandatory 24-month continuous waiting period. Coverage is limited to two deliveries during the lifetime of the policy. Newborn baby medical care is covered from Day 1 up to Day 90 including mandatory vaccinations."},
            {"8", "Organ Donor Medical Expenses",
                    "Covers in-patient surgical and hospitalization expenses incurred by the organ donor for harvesting an organ for transplantation into the insured person, provided the transplant complies with the Transplantation of Human Organs Act. Donor screening tests and post-harvest complications are excluded."},
            {"9", "Domiciliary Hospitalization (Home Treatment)",
                    "Covers medical treatment taken at home for a period exceeding 3 consecutive days when the patient cannot be moved to a hospital due to medical condition or non-availability of hospital beds, subject to a sub-limit of 10 percent of Sum Insured (INR 150,000). Asthma, bronchitis, diabetes, and hypertension are excluded from domiciliary cover."},
            {"10", "Modern Treatments & Robotic Surgery",
                    "Covers advanced medical procedures up to 50 percent of Sum Insured including robotic-assisted surgery, uterine artery embolization, balloon sinuplasty, deep brain stimulation, stereotactic radio surgeries, oral chemotherapy, and stem cell therapy for hematopoietic malignancies."},
            {"11", "Annual Preventive Health Checkup",
                    "Every adult insured member is eligible for one cashless preventive health checkup per policy year regardless of claim history, up to INR 3,500 per adult. Covered tests include Complete Blood Count, Lipid Profile, HbA1c, Liver Function Test, Kidney Function Test, ECG, and Thyroid Profile."},
            {"12", "No-Claim Bonus (Cumulative Bonus)",
                    "For every claim-free policy year, the Sum Insured increases by 20 percent as a No-Claim Bonus, up to a maximum cumulative bonus of 100 percent of the Base Sum Insured (doubling coverage from INR 1,500,000 to INR 3,000,000). If a claim is made, the bonus reduces by 20 percent at next renewal without reducing Base Sum Insured."},
            {"13", "Automatic Sum Insured Restoration",
                    "If the Base Sum Insured and accrued No-Claim Bonus are exhausted due to valid claims during a policy year, ShieldSure automatically restores 100 percent of the Base Sum Insured once per policy year for subsequent unrelated illnesses or for any other insured family member."},
            {"14", "AYUSH Treatment Coverage",
                    "In-patient hospitalization expenses for Ayurveda, Yoga, Naturopathy, Unani, Siddha, and Homeopathy (AYUSH) treatments are covered up to INR 100,000 per policy year when availed at a government-accredited AYUSH hospital or NABH-certified AYUSH center."},
            {"15", "Mental Health & Psychiatric Hospitalization",
                    "Covers in-patient hospitalization for acute psychiatric disorders, severe depression, schizophrenia, and bipolar disorder at licensed mental health institutions up to INR 200,000 per policy year. Outpatient counseling and substance-abuse rehabilitation remain excluded unless specifically endorsed."},
            {"16", "Waiting Periods - Initial 30-Day Waiting Period",
                    "No claim is payable for any illness contracted or diagnosed within the first 30 days from the policy inception date. Accidental bodily injuries requiring immediate hospitalization are covered from Day 1 with zero waiting period."},
            {"17", "Waiting Periods - Specified Slow-Growing Diseases (24 Months)",
                    "A 24-month continuous waiting period applies to specific slow-growing conditions including cataract, hernia, hydrocele, gallstones, kidney stones, piles, sinusitis, benign prostatic hypertrophy, joint replacement surgery (unless due to accident), and hysterectomy."},
            {"18", "Waiting Periods - Pre-Existing Diseases (36 Months)",
                    "Any pre-existing disease (PED) diagnosed or treated within 36 months prior to the first policy inception date is covered only after 36 consecutive months of continuous coverage under POL-HEALTH-2026. Non-disclosure of known pre-existing conditions may void the policy."},
            {"19", "Permanent Exclusions - Cosmetic, Dental & Vision",
                    "Policy POL-HEALTH-2026 permanently excludes cosmetic or plastic surgery (unless medically necessary reconstructive surgery after an accident or cancer), routine dental procedures, root canals, braces, dentures, spectacles, contact lenses, and laser refractive eye surgery (LASIK) below 7.5 diopters."},
            {"20", "Permanent Exclusions - Adventure Sports, War & Self-Harm",
                    "Claims arising from participation in hazardous adventure sports (skydiving, scuba diving, bungee jumping, motor racing), intentional self-injury, suicide attempts, war, nuclear contamination, or alcohol and drug abuse are permanently excluded from coverage."}
    };

    @Test
    void generateFortyPageHealthPolicyPdf() throws IOException {
        Path outputPath = Path.of("src/main/resources/policies/POL-HEALTH-2026.pdf");
        Files.createDirectories(outputPath.getParent());

        try (PDDocument doc = new PDDocument()) {
            // Generate 40 pages: each of the 20 chapters spans 2 detailed pages (Policy Clause + Detailed Operational Rules)
            for (int i = 0; i < CHAPTERS.length; i++) {
                String num = CHAPTERS[i][0];
                String title = CHAPTERS[i][1];
                String body = CHAPTERS[i][2];

                int pageA = (i * 2) + 1;
                int pageB = (i * 2) + 2;

                addPage(doc, pageA,
                        "SHIELDSURE HEALTH POLICY (POL-HEALTH-2026) - Page " + pageA + " of 40",
                        "Section " + num + "A: " + title,
                        body + " All claims under Section " + num + " are subject to medical necessity verification by ShieldSure Medical Review Board and standard policy terms. "
                                + "Policyholders must present their e-Health Card and government photo ID at any of our 12,500 empanelled cashless network hospitals across India. "
                                + "For planned admissions, pre-authorization must be submitted at least 48 hours prior to hospitalization; for emergency admissions, within 24 hours of admission.");

                addPage(doc, pageB,
                        "SHIELDSURE HEALTH POLICY (POL-HEALTH-2026) - Page " + pageB + " of 40",
                        "Section " + num + "B: Claim Documentation, Co-Pay & Audit Rules for " + title,
                        "Required documents for reimbursement under Section " + num + " (" + title + ") include original discharge summary, itemized hospital bill, paid receipts, diagnostic lab reports, and attending physician prescription. "
                                + "Claims must be submitted within 15 days from the date of hospital discharge. "
                                + "A mandatory 10 percent co-payment applies for insured members entering the policy above age 60. "
                                + "If a policyholder opts for a hospital room category higher than Single Private AC Room, proportionate deduction applies to associated surgeon, anesthetist, and diagnostic charges. "
                                + "Fraudulent or inflated hospital bills will be rejected and reported to the Insurance Information Bureau.");
            }

            doc.save(outputPath.toFile());
        }
    }

    private void addPage(PDDocument doc, int pageNum, String header, String heading, String paragraph) throws IOException {
        PDPage page = new PDPage(PDRectangle.A4);
        doc.addPage(page);

        PDType1Font boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        PDType1Font regularFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            cs.beginText();
            cs.setFont(boldFont, 10);
            cs.newLineAtOffset(50, 790);
            cs.showText(header);
            cs.endText();

            cs.beginText();
            cs.setFont(boldFont, 13);
            cs.newLineAtOffset(50, 755);
            cs.showText(heading);
            cs.endText();

            List<String> lines = wrapText(paragraph, 82);
            float y = 725;
            for (String line : lines) {
                cs.beginText();
                cs.setFont(regularFont, 11);
                cs.newLineAtOffset(50, y);
                cs.showText(line);
                cs.endText();
                y -= 18;
            }
        }
    }

    private List<String> wrapText(String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (current.length() + word.length() + 1 > maxChars) {
                lines.add(current.toString());
                current = new StringBuilder(word);
            } else {
                if (!current.isEmpty()) current.append(" ");
                current.append(word);
            }
        }
        if (!current.isEmpty()) lines.add(current.toString());
        return lines;
    }
}
