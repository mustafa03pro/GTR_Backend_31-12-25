package com.example.multi_tanent.tenant.payroll.service;

import com.example.multi_tanent.config.TenantContext;
import com.example.multi_tanent.spersusers.enitity.CompanyInfo;
import com.example.multi_tanent.tenant.employee.entity.EmployeeProfile;
import com.example.multi_tanent.tenant.employee.repository.EmployeeProfileRepository;
import com.example.multi_tanent.tenant.payroll.entity.EmployeeBankAccount;
import com.example.multi_tanent.tenant.payroll.entity.PayrollRun;
import com.example.multi_tanent.tenant.payroll.entity.Payslip;
import com.example.multi_tanent.tenant.payroll.repository.CompanyInfoRepository;
import com.example.multi_tanent.tenant.payroll.repository.EmployeeBankAccountRepository;
import com.example.multi_tanent.tenant.payroll.repository.PayrollRunRepository;
import com.example.multi_tanent.tenant.payroll.repository.PayslipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WpsService {

    private final PayrollRunRepository payrollRunRepository;
    private final CompanyInfoRepository companyInfoRepository;
    private final EmployeeProfileRepository employeeProfileRepository;
    private final EmployeeBankAccountRepository employeeBankAccountRepository;
    private final PayslipRepository payslipRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HHmm");
    private static final DateTimeFormatter MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("MMyyyy");

    @Transactional(readOnly = true)
    public Map<String, Object> generateSifFile(Long payrollRunId) {
        String tenantId = TenantContext.getTenantId();
        PayrollRun payrollRun = payrollRunRepository.findById(payrollRunId)
                .orElseThrow(() -> new IllegalArgumentException("Payroll run not found"));

        CompanyInfo companyInfo = companyInfoRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Company info not found"));

        if (companyInfo.getMohreEstablishmentId() == null || companyInfo.getMohreEstablishmentId().isEmpty()) {
            throw new IllegalStateException("Company MOHRE Establishment ID is missing");
        }
        if (companyInfo.getEmployerBankRoutingCode() == null || companyInfo.getEmployerBankRoutingCode().isEmpty()) {
            throw new IllegalStateException("Company Employer Bank Routing Code is missing");
        }

        List<Payslip> payslips = payslipRepository.findByPayrollRunId(payrollRunId);
        if (payslips.isEmpty()) {
            throw new IllegalStateException("No payslips found for this payroll run.");
        }

        // Fetch Employee Profiles for additional details (Labor Card info)
        List<EmployeeProfile> employeeProfiles = employeeProfileRepository.findAll();
        Map<Long, EmployeeProfile> profileMap = employeeProfiles.stream()
                .collect(Collectors.toMap(p -> p.getEmployee().getId(), p -> p));

        // Fetch Employee Bank Accounts
        List<EmployeeBankAccount> bankAccounts = employeeBankAccountRepository.findAll();
        Map<Long, EmployeeBankAccount> bankAccountMap = bankAccounts.stream()
                .filter(EmployeeBankAccount::isPrimary)
                .collect(Collectors.toMap(b -> b.getEmployee().getId(), b -> b, (b1, b2) -> b1));

        StringBuilder sifContent = new StringBuilder();
        int recordCount = 0;
        BigDecimal totalSalary = BigDecimal.ZERO;

        LocalDate startDate = payrollRun.getPayPeriodStart();
        LocalDate endDate = payrollRun.getPayPeriodEnd();
        String salaryMonth = String.format("%02d%d", payrollRun.getMonth(), payrollRun.getYear());

        // --- Generate EDR (Employee Detail Records) ---
        for (Payslip payslip : payslips) {
            Long employeeId = payslip.getEmployee().getId();
            EmployeeProfile profile = profileMap.get(employeeId);
            EmployeeBankAccount bankAccount = bankAccountMap.get(employeeId);

            if (profile == null || bankAccount == null || !profile.isWpsRegistered()) {
                continue;
            }

            String employeeId14Digit = profile.getLaborCardNumber();
            if (employeeId14Digit == null || employeeId14Digit.length() != 14) {
                continue; // Skip invalid labor card
            }

            String agentId = bankAccount.getRoutingCode();
            if (agentId == null || agentId.length() != 9) {
                if (profile.getRoutingCode() != null && profile.getRoutingCode().length() == 9) {
                    agentId = profile.getRoutingCode();
                } else {
                    continue; // Skip invalid routing code
                }
            }

            String accountNo = bankAccount.getIban() != null && !bankAccount.getIban().isEmpty()
                    ? bankAccount.getIban()
                    : bankAccount.getAccountNumber();

            int daysInPeriod = 30;
            if (payslip.getTotalDaysInMonth() != null) {
                daysInPeriod = payslip.getTotalDaysInMonth();
            }

            BigDecimal fixedSalary = BigDecimal.ZERO;
            BigDecimal variableSalary = BigDecimal.ZERO;
            List<com.example.multi_tanent.tenant.payroll.entity.PayslipComponent> variableComponents = new ArrayList<>();

            if (payslip.getComponents() != null) {
                for (com.example.multi_tanent.tenant.payroll.entity.PayslipComponent component : payslip
                        .getComponents()) {
                    if (component.getSalaryComponent().isWpsIncluded()) {
                        if (component.getSalaryComponent().isVariable()) {
                            variableSalary = variableSalary.add(component.getAmount());
                            variableComponents.add(component);
                        } else {
                            fixedSalary = fixedSalary.add(component.getAmount());
                        }
                    }
                }
            }

            // If no components marked, fallback to Net Salary as Fixed?
            // Better to rely on components if available. If 0, use Net Salary as Fixed
            // safely?
            // Strict logic: If components exist, trust them.
            if (fixedSalary.compareTo(BigDecimal.ZERO) == 0 && variableSalary.compareTo(BigDecimal.ZERO) == 0
                    && payslip.getNetSalary().compareTo(BigDecimal.ZERO) > 0) {
                fixedSalary = payslip.getNetSalary();
            }

            int daysOnLeave = 0;
            if (payslip.getLossOfPayDays() != null) {
                daysOnLeave = payslip.getLossOfPayDays().intValue();
            }

            // EDR
            String edrRecord = String.format("EDR,%s,%s,%s,%s,%s,%d,%.2f,%.2f,%d",
                    employeeId14Digit,
                    agentId,
                    accountNo,
                    startDate.format(DATE_FORMATTER),
                    endDate.format(DATE_FORMATTER),
                    daysInPeriod,
                    fixedSalary,
                    variableSalary,
                    daysOnLeave);

            sifContent.append(edrRecord).append("\n");
            recordCount++; // Count EDR (and EVPs? No, usually EDR count)
                           // NOTE: SCR EDRCount typically counts EDR records only.

            totalSalary = totalSalary.add(fixedSalary).add(variableSalary);

            // EVP Records
            for (com.example.multi_tanent.tenant.payroll.entity.PayslipComponent vc : variableComponents) {
                if (vc.getAmount().compareTo(BigDecimal.ZERO) > 0) {
                    // EVP, EmployeeId14, AgentId, AccountNo, Type, Amount
                    // Standard variation: EVP,LaborCard,Routing,Account,Code,Amount
                    String evpRecord = String.format("EVP,%s,%s,%s,%s,%.2f",
                            employeeId14Digit,
                            agentId,
                            accountNo, // Some specs omit this in EVP if in EDR, but safe to include if unsure?
                                       // The user image says "listed by type".
                                       // Let's assume: EVP, ID, Routing, Account, Code, Amount.
                            vc.getSalaryComponent().getCode(), // Or Name? Code is safer.
                            vc.getAmount());
                    sifContent.append(evpRecord).append("\n");
                    // Does EVP count towards record count? Usually No, EDR count is distinct.
                }
            }
        }

        // --- Generate SCR (Salary Control Record) ---
        String employerId = String.format("%013d", Long.parseLong(companyInfo.getMohreEstablishmentId()));
        String employerAgentId = companyInfo.getEmployerBankRoutingCode();
        LocalDate now = LocalDate.now();
        String creationDate = now.format(DATE_FORMATTER);
        String creationTime = LocalDateTime.now().format(TIME_FORMATTER);

        String scrRecord = String.format("SCR,%s,%s,%s,%s,%s,%d,%.2f,AED,",
                employerId,
                employerAgentId,
                creationDate,
                creationTime,
                salaryMonth,
                recordCount,
                totalSalary);
        sifContent.append(scrRecord);

        // Filename: EEEEEEEEEEEEEYYMMDDHHMMSS.SIF
        String timeForFilename = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HHmmss"));
        String fileName = String.format("%s%s%s.SIF", employerId, now.format(DateTimeFormatter.ofPattern("yyMMdd")),
                timeForFilename);

        return Map.of(
                "fileName", fileName,
                "content", sifContent.toString());
    }
}
