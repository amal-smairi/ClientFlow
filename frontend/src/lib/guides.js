export const guides = [
  {
    id: 'getting-started',
    category: 'Getting started',
    title: 'Set up your workspace',
    excerpt: 'Company settings, team invitations, and the first records.',
    sections: [
      [
        'Confirm your company',
        'An administrator opens Settings → Company setup to save the company name, phone, employee count, timezone, language, and currency. Existing settings are retained. Sample records are optional and are identified separately.',
      ],
      [
        'Invite your colleagues',
        'Open Users & roles and choose Invite user. Enter their name, email, and role. The invitation is delivered through the configured email service. The recipient uses the invitation link to choose a password.',
      ],
      [
        'Create your first lead',
        'Open Leads and choose Create. Add the person’s name, contact information, company, and status. Save the record to open its Overview, Timeline, Notes, and Attachments.',
      ],
    ],
  },
  {
    id: 'lead-conversion',
    category: 'Sales',
    title: 'Convert a qualified lead',
    excerpt: 'Keep a person, company, and deal connected.',
    sections: [
      [
        'Qualify the lead',
        'Use the lead’s status and score to record qualification. Add notes and schedule follow-up activities so the next person can understand the conversation.',
      ],
      [
        'Choose the relationships',
        'Open the lead and choose Convert lead. Select an existing Account and Contact, or create them from the lead. A Contact represents a person; an Account represents a company.',
      ],
      [
        'Create an optional deal',
        'Choose whether to create a deal, enter its title and value, and submit. A conversion reports its actual operation status. If a request fails, retry the same operation to avoid creating duplicate records.',
      ],
    ],
  },
  {
    id: 'csv-import',
    category: 'Getting started',
    title: 'Import and export a CSV',
    excerpt: 'Map columns, review errors, and export the visible page.',
    sections: [
      [
        'Prepare the file',
        'Use a CSV with a header row. Include the required fields shown in the create form. Keep the import to 1,000 rows per file. Use explicit dates and numeric values without currency symbols.',
      ],
      [
        'Map and import',
        'Open a module and choose Import. Map each source column to a CRM field, review the preview, and start the import. The results show successful and failed rows; use the row errors to correct the source file.',
      ],
      [
        'Export what you see',
        'Export page downloads the current page and selected columns. Apply filters and sorting first. This action does not silently export records from other pages.',
      ],
    ],
  },
  {
    id: 'pipelines',
    category: 'Sales',
    title: 'Manage a sales pipeline',
    excerpt: 'Define stages and keep deal progress visible.',
    sections: [
      [
        'Configure stages',
        'An administrator opens Settings → Pipelines to create a pipeline and maintain its stages. Each stage has a code, label, probability, and closed/won status.',
      ],
      [
        'Move a deal',
        'Choose a pipeline and stage when creating or editing a deal. Use expected close dates and probabilities consistently. Record stage changes are available in the timeline.',
      ],
      [
        'Review the forecast',
        'Forecasts calculate visible deal values and weighted values from the saved probabilities. Review the date range and currency before using the totals.',
      ],
    ],
  },
  {
    id: 'integrations',
    category: 'Connections',
    title: 'Test an integration safely',
    excerpt: 'Understand disconnected, sandbox, and live delivery states.',
    sections: [
      [
        'Choose a provider',
        'Open Connections to see the saved state of each provider. A provider stays disconnected until its adapter and account configuration are available.',
      ],
      [
        'Use the sandbox',
        'SMTP and webhooks support sandbox tests. A sandbox result records a local test receipt and is labelled Sandbox validated. It does not mean a message reached a live recipient.',
      ],
      [
        'Check receipts',
        'Review delivery receipts for the actual outcome and errors. Live connections require server-side provider configuration. Test retries and failures before sending production messages.',
      ],
    ],
  },
  {
    id: 'permissions',
    category: 'Administration',
    title: 'Understand roles and permissions',
    excerpt: 'Give people the access their work requires.',
    sections: [
      [
        'Choose a role',
        'Administrators manage the team’s roles. Sales, Marketing, and Support roles receive the permissions defined for their responsibilities. Ordinary users cannot grant themselves access.',
      ],
      [
        'Review direct permissions',
        'Users & roles shows effective permissions separately from directly granted permissions. Inherited role permissions are read-only. An administrator can add or remove direct grants.',
      ],
      [
        'Respect record access',
        'The server checks company context, module permissions, and record ownership. A page may show a permission error when an operation is outside your access. Ask your administrator to review the role rather than sharing credentials.',
      ],
    ],
  },
  {
    id: 'reports',
    category: 'Reporting',
    title: 'Build a report from CRM records',
    excerpt: 'Choose a source, fields, filters, and a grouping.',
    sections: [
      [
        'Choose the source',
        'Open Reports and create a report. Select an available module and its fields. Optional filters restrict the source records before aggregation.',
      ],
      [
        'Add a grouping',
        'Group by a supported field and choose a count, sum, or average. Numeric aggregates require a numeric source field. Save the definition, then run it against current data.',
      ],
      [
        'Review the result',
        'Reports use the records your permissions allow. An unavailable source is an error, not a zero total. Export the generated result as CSV when you need to share it.',
      ],
    ],
  },
  {
    id: 'inventory',
    category: 'Sales',
    title: 'Create a quote and invoice',
    excerpt: 'Keep line items and totals connected through document conversions.',
    sections: [
      [
        'Create the quote',
        'Add products and line items with quantity, unit price, discount percentage, and tax percentage. The server calculates and persists the document totals.',
      ],
      [
        'Review and convert',
        'Open a saved quote, review its currency and calculated totals, and choose Create sales order. Open the sales order to create an invoice. These actions retain the source relationship.',
      ],
      [
        'Keep a reliable record',
        'Use the saved document values when reviewing totals. Changing a product’s current price does not replace the historical line items in an existing document.',
      ],
    ],
  },
];
export const findGuides = (query = '', category = 'All') =>
  guides.filter(
    (guide) =>
      (category === 'All' || guide.category === category) &&
      (guide.title + ' ' + guide.excerpt + ' ' + guide.sections.flat().join(' '))
        .toLowerCase()
        .includes(query.toLowerCase()),
  );
