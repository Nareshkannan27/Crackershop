package com.example.crackershop.service;

import com.example.crackershop.entity.*;
import com.example.crackershop.repository.*;
import com.itextpdf.text.Font;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;


import com.itextpdf.text.pdf.*;


import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;


@Service
public class OrderService {

    @Autowired private OrderRepository orderRepo;
    @Autowired private ProductRepository productRepo;
    @Autowired private ProductService productService;

    // OrderService.java
    public OrderEntity placeOrder(OrderEntity orderReq) {
        OrderEntity order = new OrderEntity();
        order.setCustomerName(orderReq.getCustomerName());
        order.setPhone(orderReq.getPhone());
        order.setEmail(orderReq.getEmail());
        order.setAddress(orderReq.getAddress());

        double orderTotal = 0.0;

        for (OrderItem itemReq : orderReq.getItems()) {
            Product p = productRepo.findById(itemReq.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            int qty = itemReq.getQuantity();
            double basePrice = (qty >= p.getWholesaleMinQty()) ? p.getWholesalePrice() : p.getRetailPrice();
            double discountPct = (p.getDiscountPercent() == 0) ? 0.0 : (p.getDiscountPercent() / 100.0);
            double discountedUnit = basePrice * (1 - discountPct);
            double lineTotal = discountedUnit * qty;

            OrderItem newItem = new OrderItem();
            newItem.setOrder(order);
            newItem.setProductId(p.getId());
            newItem.setProductName(p.getName());
            newItem.setProductPrice(basePrice);   // snapshot base price (retail/wholesale)
            newItem.setQuantity(qty);
            newItem.setPrice(lineTotal);          // final line total after discount

            order.getItems().add(newItem);

            orderTotal += lineTotal;

            // reduce stock
            p.setStock(p.getStock() - qty);
            productRepo.save(p);
        }

        order.setTotalPrice(orderTotal);
        return orderRepo.save(order);
    }





    public List<OrderEntity> getAllOrders() {
        return orderRepo.findAll();
    }

    // Export all orders to Excel (one row per order, items combined without qty/price)
    public void exportOrdersExcel(HttpServletResponse response) throws Exception {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=orders.xlsx");

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Orders");

        // Header row
        Row header = sheet.createRow(0);
        header.createCell(0).setCellValue("Order ID");
        header.createCell(1).setCellValue("Customer");
        header.createCell(2).setCellValue("Phone");
        header.createCell(3).setCellValue("Email");
        header.createCell(4).setCellValue("Address");
        header.createCell(5).setCellValue("Products");   // merged product names only
        header.createCell(6).setCellValue("Total");      // final total

        int rowIdx = 1;
        for (OrderEntity order : orderRepo.findAll()) {
            // ✅ Collect product names
            String productNames = order.getItems().stream()
                    .map(OrderItem::getProductName)
                    .distinct() // optional: remove duplicates
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");

            // ✅ Calculate final total
            double total = order.getItems().stream()
                    .mapToDouble(OrderItem::getPrice)
                    .sum();

            // ✅ Write single row per order
            Row row = sheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(order.getId());
            row.createCell(1).setCellValue(order.getCustomerName());
            row.createCell(2).setCellValue(order.getPhone());
            row.createCell(3).setCellValue(order.getEmail());
            row.createCell(4).setCellValue(order.getAddress());
            row.createCell(5).setCellValue(productNames);
            row.createCell(6).setCellValue(total);
        }

        workbook.write(response.getOutputStream());
        workbook.close();
    }


    public void confirmOrder(Long id) {
        OrderEntity order = orderRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found"));
        order.setStatus("Confirmed");
        orderRepo.save(order);
    }
    public void generateInvoice(Long id, HttpServletResponse response) throws Exception {
        OrderEntity order = orderRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        // ---- Config ----
        final String SHOP_NAME = "Sangeetha Agencies";
        final String SHOP_ADDR = "80/1 1 Cross, Baglur Road, Hosur - 635109";
        final String SHOP_PHONES = "Mob: 9047350003, 7358288557";
        final String SHOP_GSTIN = "33AJWPP9771C1ZM";
        final String SHOP_LICENSE = "E/SC/TN/24/371 (E20889)";
        final String INVOICE_PREFIX = "SA";
        final String TERM = "Cash";
        final String STATE = "33 Tamil Nadu";
        final double GST_PERCENT = 18.0;
        final double CGST_RATE = 9.0, SGST_RATE = 9.0;

        // ---- Calc totals ----
        double totalBeforeDiscount = 0;
        int sno = 1;
        java.util.List<String[]> rows = new java.util.ArrayList<>();

        for (OrderItem it : order.getItems()) {
            int qty = it.getQuantity();

            Product product = productRepo.findById(it.getProductId()).orElse(null);

            double rate;
            if (product != null) {
                rate = qty >= product.getWholesaleMinQty()
                        ? product.getWholesalePrice()
                        : product.getRetailPrice();
            } else {
                rate = it.getProductPrice();
            }

            double lineTotal = rate * qty;
            totalBeforeDiscount += lineTotal;

            rows.add(new String[]{
                    String.valueOf(sno++),
                    it.getProductName(),
                    String.valueOf(qty),
                    fmt2(rate),
                    fmt2(lineTotal)
            });
        }

        double discountPercent = 50.0;
        double discountAmt = totalBeforeDiscount * discountPercent / 100;
        double valueAmt = totalBeforeDiscount - discountAmt;
        long netRounded = Math.round(valueAmt);
        double roundOff = netRounded - valueAmt;

        // GST calc
        double taxable = valueAmt / (1 + GST_PERCENT / 100);
        double cgstAmt = taxable * (CGST_RATE / 100);
        double sgstAmt = taxable * (SGST_RATE / 100);

        // ---- Setup PDF ----
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=invoice_" + id + ".pdf");

        Document doc = new Document(PageSize.A4, 20, 20, 40, 80); // bottom margin bigger for footer
        PdfWriter writer = PdfWriter.getInstance(doc, response.getOutputStream());
        writer.setPageEvent(new InvoiceFooter()); // custom footer
        doc.open();

        Font fTitle = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14);
        Font fNorm = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font fBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);

        // ---- Header ----
        PdfPTable header = new PdfPTable(1);
        header.setWidthPercentage(100);
        PdfPCell hc = new PdfPCell();
        hc.setPadding(6);
        hc.setHorizontalAlignment(Element.ALIGN_CENTER);
        hc.addElement(new Paragraph(SHOP_NAME, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16)));
        hc.addElement(new Paragraph(SHOP_ADDR, fNorm));
        hc.addElement(new Paragraph(SHOP_PHONES, fNorm));
        header.addCell(hc);
        doc.add(header);

        doc.add(Chunk.NEWLINE);

        PdfPTable gstLic = new PdfPTable(2);
        gstLic.setWidthPercentage(100);
        gstLic.addCell(boxCell("GSTIN : " + SHOP_GSTIN, fNorm));
        gstLic.addCell(boxCell("License No. : " + SHOP_LICENSE, fNorm));
        doc.add(gstLic);

        Paragraph ti = new Paragraph("TAX INVOICE", fTitle);
        ti.setAlignment(Element.ALIGN_CENTER);
        ti.setSpacingBefore(10);
        ti.setSpacingAfter(10);
        doc.add(ti);

        // ---- Customer + Invoice Info ----
        PdfPTable info = new PdfPTable(new float[]{50, 50});
        info.setWidthPercentage(100);

        PdfPCell to = new PdfPCell();
        to.addElement(new Paragraph("To: " + order.getCustomerName(), fNorm));
        to.addElement(new Paragraph("State: " + STATE, fNorm));
        to.addElement(new Paragraph("Ph: " + order.getPhone(), fNorm));
        to.setPadding(5);
        info.addCell(to);

        PdfPCell inv = new PdfPCell();
        String invNo = INVOICE_PREFIX + String.format("%04d", id);
        LocalDateTime now = LocalDateTime.now();
        inv.addElement(new Paragraph("Invoice No : " + invNo, fNorm));
        inv.addElement(new Paragraph("Date : " + now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), fNorm));
        inv.addElement(new Paragraph("Time : " + now.format(DateTimeFormatter.ofPattern("hh:mm a")), fNorm));
        inv.addElement(new Paragraph("Due Date : " + now.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")), fNorm));
        inv.addElement(new Paragraph("Term : " + TERM, fNorm));
        inv.setPadding(5);
        info.addCell(inv);

        doc.add(info);
        doc.add(Chunk.NEWLINE);

        // ---- Items Table ----
        PdfPTable tbl = new PdfPTable(new float[]{8, 46, 10, 18, 18});
        tbl.setWidthPercentage(100);
        tbl.setHeaderRows(2); // header repeats if new page

        addHeader(tbl, "SNO", fBold);
        addHeader(tbl, "Description of Goods", fBold);
        addHeader(tbl, "Qty", fBold);
        addHeader(tbl, "Rate/Pcs", fBold);
        addHeader(tbl, "Amount", fBold);

        PdfPCell hsn = new PdfPCell(new Phrase("HSNCode : 36041000      GST% : " + GST_PERCENT, fNorm));
        hsn.setColspan(5);
        tbl.addCell(hsn);

        for (String[] r : rows) {
            tbl.addCell(centerCell(r[0], fNorm));
            tbl.addCell(new PdfPCell(new Phrase(r[1], fNorm)));
            tbl.addCell(centerCell(r[2], fNorm));
            tbl.addCell(rightCell(r[3], fNorm));
            tbl.addCell(rightCell(r[4], fNorm));
        }
        doc.add(tbl);

        doc.add(Chunk.NEWLINE);

        // ---- Totals ----
        PdfPTable tot = new PdfPTable(new float[]{60, 20, 20});
        tot.setWidthPercentage(100);
        tot.setSpacingBefore(10);
        tot.addCell(emptyCell());
        tot.addCell(boxCell("Total :", fBold));
        tot.addCell(rightCell(fmt2(totalBeforeDiscount), fNorm));
        tot.addCell(emptyCell());
        tot.addCell(boxCell("Discount " + fmt1(discountPercent) + "% :", fBold));
        tot.addCell(rightCell("-" + fmt2(discountAmt), fNorm));
        tot.addCell(emptyCell());
        tot.addCell(boxCell("Value :", fBold));
        tot.addCell(rightCell(fmt2(valueAmt), fNorm));
        tot.addCell(emptyCell());
        tot.addCell(boxCell("Round Off :", fBold));
        tot.addCell(rightCell(fmt2(roundOff), fNorm));
        tot.addCell(emptyCell());
        tot.addCell(boxCell("Net Amount :", fBold));
        tot.addCell(rightCell("₹ " + fmt0(netRounded), fBold));
        doc.add(tot);

        Paragraph words = new Paragraph("Rupees " + toWords(netRounded) + " Only", fBold);
        words.setSpacingBefore(10);
        doc.add(words);

        // ---- Tax Summary ----
        doc.add(Chunk.NEWLINE);
        PdfPTable taxTable = new PdfPTable(5);
        taxTable.setWidthPercentage(100);
        taxTable.setWidths(new int[]{20, 15, 15, 15, 15});

        taxTable.addCell("Taxable Amount");
        taxTable.addCell("CGST Rate");
        taxTable.addCell("CGST Amount");
        taxTable.addCell("SGST Rate");
        taxTable.addCell("SGST Amount");

        taxTable.addCell(fmt2(taxable));
        taxTable.addCell(fmt1(CGST_RATE) + "%");
        taxTable.addCell(fmt2(cgstAmt));
        taxTable.addCell(fmt1(SGST_RATE) + "%");
        taxTable.addCell(fmt2(sgstAmt));
        doc.add(taxTable);

        // ---- Bank Details ----
        doc.add(Chunk.NEWLINE);
        Paragraph bank = new Paragraph(
                "A/No.: 919020019906758\nAxis Bank, Hosur Branch\nIFSC Code: UTIB0000535",
                fBold
        );
        bank.setAlignment(Element.ALIGN_RIGHT);
        doc.add(bank);

        doc.close();
    }




    /* ====== Helper methods ====== */
    private static PdfPCell boxCell(String txt, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(txt, f));
        c.setPadding(5);
        return c;
    }
    private static PdfPCell centerCell(String txt, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(txt, f));
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        return c;
    }
    private static PdfPCell rightCell(String txt, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(txt, f));
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return c;
    }
    private static PdfPCell emptyCell() {
        PdfPCell c = new PdfPCell(new Phrase(""));
        c.setBorder(Rectangle.NO_BORDER);
        return c;
    }
    private static void addHeader(PdfPTable t, String txt, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(txt, f));
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setBackgroundColor(new BaseColor(230,230,230));
        t.addCell(c);
    }
    private static final DecimalFormat DF0 = new DecimalFormat("#,##0");
    private static final DecimalFormat DF1 = new DecimalFormat("#,##0.0");
    private static final DecimalFormat DF2 = new DecimalFormat("#,##0.00");
    private static String fmt0(long n){ return DF0.format(n); }
    private static String fmt1(double d){ return DF1.format(d); }
    private static String fmt2(double d){ return DF2.format(d); }

    /** Convert numbers to words (simplified) */
    private static String toWords(long n) {
        if (n == 0) return "Zero";
        String[] units = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
                "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"};
        String[] tens = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"};

        StringBuilder sb = new StringBuilder();
        if (n / 1000 > 0) {
            sb.append(toWords(n / 1000)).append(" Thousand ");
            n %= 1000;
        }
        if (n / 100 > 0) {
            sb.append(toWords(n / 100)).append(" Hundred ");
            n %= 100;
        }
        if (n > 0) {
            if (n < 20) sb.append(units[(int) n]);
            else {
                sb.append(tens[(int) (n / 10)]);
                if (n % 10 > 0) sb.append(" ").append(units[(int) (n % 10)]);
            }
        }
        return sb.toString().trim();
    }

    private static class InvoiceFooter extends PdfPageEventHelper {
        private Font fNorm = FontFactory.getFont(FontFactory.HELVETICA, 9);
        private Font fBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfPTable footer = new PdfPTable(1);
            footer.setTotalWidth(document.getPageSize().getWidth() - document.leftMargin() - document.rightMargin());

            // Notes section
            PdfPCell notes = new PdfPCell();
            notes.setBorder(Rectangle.NO_BORDER);
            notes.addElement(new Paragraph("E.&O.E", fNorm));
            notes.addElement(new Paragraph("* Goods Once Sold cannot be taken Back or Exchange.", fNorm));
            notes.addElement(new Paragraph("* Interest @ 30% per annum will be charged for overdue bills.", fNorm));
            notes.setPaddingBottom(10); // add space below notes
            footer.addCell(notes);

            // Signature row with extra space for handwriting
            PdfPTable signTable = new PdfPTable(2);
            signTable.setWidthPercentage(100);

            PdfPCell partyCell = new PdfPCell(new Phrase("Party's Signature", fBold));
            partyCell.setFixedHeight(60); // 🔹 leave space for signature
            partyCell.setVerticalAlignment(Element.ALIGN_BOTTOM);
            signTable.addCell(partyCell);

            PdfPCell agencyCell = new PdfPCell(new Phrase("For Sangeetha Agencies", fBold));
            agencyCell.setFixedHeight(60); // 🔹 same height
            agencyCell.setVerticalAlignment(Element.ALIGN_BOTTOM);
            agencyCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            signTable.addCell(agencyCell);

            PdfPCell signWrap = new PdfPCell(signTable);
            signWrap.setBorder(Rectangle.NO_BORDER);
            footer.addCell(signWrap);

            // Place at bottom
            footer.writeSelectedRows(0, -1,
                    document.leftMargin(),
                    document.bottomMargin() + 50, // lift slightly above edge
                    writer.getDirectContent());
        }
    }

}